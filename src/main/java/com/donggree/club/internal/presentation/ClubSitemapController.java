package com.donggree.club.internal.presentation;

import com.donggree.club.internal.application.ClubQueryService;
import com.donggree.club.internal.application.readmodel.ClubSitemapEntryReadModel;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 검색 엔진용 동아리 사이트맵. 비로그인 공개이며 목록에 보이는 동아리의 FE 주소(/clubs/{id})만 싣는다.
 * 운영에서는 사이트 도메인의 /api/** 가 BE로 프록시되어 robots.txt의 Sitemap 주소로 쓴다(장소 사이트맵과 같은 방식).
 */
@RestController
@RequestMapping("/api/sitemap")
public class ClubSitemapController {

    static final String DEFAULT_SITE_URL = "https://donggree.site";
    private static final MediaType XML_UTF8 = new MediaType(MediaType.APPLICATION_XML, StandardCharsets.UTF_8);
    private static final Duration MAX_AGE = Duration.ofHours(1);

    private final ClubQueryService clubQueryService;
    private final String siteUrl;

    /** @param siteUrl 동아리 주소의 기준 사이트 주소(app.sitemap.site-url). 비면 기본 주소, 끝의 '/'는 뺀다 */
    public ClubSitemapController(
            ClubQueryService clubQueryService,
            @Value("${app.sitemap.site-url:" + DEFAULT_SITE_URL + "}") String siteUrl) {
        this.clubQueryService = clubQueryService;
        this.siteUrl = normalize(siteUrl);
    }

    @GetMapping("/clubs.xml")
    public ResponseEntity<String> getClubSitemap() {
        return ResponseEntity.ok()
                .contentType(XML_UTF8)
                .cacheControl(CacheControl.maxAge(MAX_AGE).cachePublic())
                .body(toXml(clubQueryService.getSitemapEntries()));
    }

    private String toXml(List<ClubSitemapEntryReadModel> entries) {
        String clubBaseUrl = escape(siteUrl) + "/clubs/";
        StringBuilder xml = new StringBuilder()
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (ClubSitemapEntryReadModel entry : entries) {
            xml.append("  <url><loc>").append(clubBaseUrl).append(entry.id()).append("</loc>");
            if (entry.updatedAt() != null) {
                xml.append("<lastmod>").append(entry.updatedAt().toLocalDate()).append("</lastmod>");
            }
            xml.append("</url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    static String normalize(String siteUrl) {
        String url = siteUrl == null || siteUrl.isBlank() ? DEFAULT_SITE_URL : siteUrl.strip();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
