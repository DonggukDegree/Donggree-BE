"""주간 디스코드 전송과 운영 알림 분리 검증. 실제 네트워크 호출 없음."""

import io
import json
import os
import sys
import tempfile
import unittest
import urllib.error
from unittest.mock import patch

import build_report as br


class DiscordTest(unittest.TestCase):
    def setUp(self):
        self.url = "https://discord.com/api/webhooks/1/test-only"
        env = {"DISCORD_WEEKLY_WEBHOOK_URL": self.url, "DISCORD_OPS_WEBHOOK_URL": "ops"}
        variables = patch.dict(os.environ, env, clear=True)
        variables.start()
        self.addCleanup(variables.stop)
        network = patch.object(br.urllib.request, "urlopen")
        self.send = network.start()
        self.addCleanup(network.stop)
        self.response = self.send.return_value.__enter__.return_value
        self.response.status = 200
        self.response.read.return_value = b'{"id":"1"}'

    def test_no_ops_fallback(self):
        del os.environ["DISCORD_WEEKLY_WEBHOOK_URL"]
        with self.assertRaisesRegex(SystemExit, "미설정"):
            br.post_weekly({})
        self.send.assert_not_called()

    def test_weekly_only_with_confirmation(self):
        os.environ["DISCORD_WEEKLY_WEBHOOK_URL"] += "?thread_id=2&wait=false"
        with patch.object(sys, "argv", ["build_report.py", "--test-webhook"]):
            br.main()
        req = self.send.call_args.args[0]
        self.assertEqual(req.full_url, self.url + "?thread_id=2&wait=true")
        self.assertTrue(req.get_header("User-agent").startswith("DiscordBot ("))
        payload = json.loads(req.data)
        self.assertIn("테스트", payload["content"])
        self.assertEqual(payload["allowed_mentions"]["parse"], [])

    def test_http_error_does_not_print_secret_or_body(self):
        self.send.side_effect = urllib.error.HTTPError(
            self.url, 403, "private", {}, io.BytesIO(b'{"code":50013,"message":"private"}')
        )
        with self.assertRaises(SystemExit) as caught:
            br.post_weekly({})
        self.assertEqual(str(caught.exception), "주간 디스코드 전송 실패 HTTP 403 (Discord 코드 50013)")
        self.send.assert_called_once()

    def test_invalid_destination_never_sent(self):
        os.environ["DISCORD_WEEKLY_WEBHOOK_URL"] = "https://example.invalid/api/webhooks/1/test"
        with self.assertRaisesRegex(SystemExit, "형식"):
            br.post_weekly({})
        self.send.assert_not_called()

    def test_message_id_required(self):
        self.response.read.return_value = b"{}"
        with self.assertRaisesRegex(SystemExit, "미확인"):
            br.post_weekly({})

    def test_post_saved_report_without_rebuilding(self):
        with tempfile.TemporaryDirectory() as folder:
            report = br.build(folder)
            with patch.object(sys, "argv", ["build_report.py", folder, "--post-only"]), patch.object(br, "build") as build:
                br.main()
                build.assert_not_called()
            payload = json.loads(self.send.call_args.args[0].data)
            self.assertEqual(payload, br.discord_payload(report))

    def test_combined_embed_size(self):
        with tempfile.TemporaryDirectory() as folder:
            report = br.build(folder)
        for section in report["sections"].values():
            section[0]["value"] = "긴 내용" * 2000
        embeds = br.discord_payload(report)["embeds"]
        self.assertLessEqual(sum(len(e["title"]) + len(e["description"]) for e in embeds), 6000)
