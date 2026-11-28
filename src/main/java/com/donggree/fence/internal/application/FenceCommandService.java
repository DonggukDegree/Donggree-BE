package com.donggree.fence.internal.application;

import com.donggree.fence.event.FenceSolvedEvent;
import com.donggree.fence.internal.application.command.FenceCompletionCommand;
import com.donggree.fence.internal.application.exception.FenceErrorCode;
import com.donggree.fence.internal.application.readmodel.FenceCompletionReadModel;
import com.donggree.fence.internal.domain.FencePlayerRepository;
import com.donggree.global.apiPayload.exception.GeneralException;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 회원의 판 완성 처리. 정답은 토큰 안의 서버 정답과 비교하고, 풀이 시간은 서버가 판을 내준 시각부터 잰다.
 *
 * <p>통계 갱신과 10P 적립(하루 한 번)은 같은 트랜잭션에서 커밋한다. 비회원은 이 요청을 보내지 않는다.
 */
@Service
@RequiredArgsConstructor
public class FenceCommandService {
    /** 사람이 풀 수 없을 만큼 빠른 완성은 받지 않는다(자동 제출 방지용 하한). */
    static final Map<Integer, Integer> MIN_SECONDS = Map.of(5, 3, 7, 5, 10, 8);

    private final FencePuzzleService puzzles;
    private final FencePlayerRepository players;
    private final FenceTicketLedger ledger;
    private final FenceClock clock;
    private final FenceQueryService queries;
    private final ApplicationEventPublisher events;

    @Transactional
    public FenceCompletionReadModel complete(Long memberId, FenceCompletionCommand command) {
        var ticket = puzzles.open(command.token());
        var puzzle = ticket.puzzle();
        byte[] state = FenceStates.parse(command.state(), puzzle.size());
        if (!puzzle.matches(FenceStates.fences(state))) throw new GeneralException(FenceErrorCode.NOT_SOLVED);
        long elapsed = Duration.between(ticket.issuedAt(), clock.now()).toSeconds();
        if (elapsed < MIN_SECONDS.get(puzzle.size())) throw new GeneralException(FenceErrorCode.NOT_SOLVED);
        int seconds = (int) Math.max(1, elapsed);
        int hints = ledger.hintsUsed(ticket.puzzleId());

        players.createIfAbsent(memberId);
        var player = players.lockByMemberId(memberId).orElseThrow();
        var today = clock.today();
        // 같은 판을 다시 보내면(응답 유실 재시도 등) 기록·적립 없이 현재 통계만 돌려준다.
        if (player.alreadyCounted(ticket.puzzleId()) || ledger.completed(ticket.puzzleId()))
            return new FenceCompletionReadModel(puzzle.size(), seconds, hints, false, today, queries.of(player, today));
        boolean newRecord = player.recordSolve(ticket.puzzleId(), today, puzzle.size(), seconds, hints == 0);
        events.publishEvent(new FenceSolvedEvent(memberId, today));
        var expiresAt = ticket.issuedAt().plus(FenceTicket.VALIDITY);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ledger.markCompleted(ticket.puzzleId(), expiresAt);
            }
        });
        return new FenceCompletionReadModel(puzzle.size(), seconds, hints, newRecord, today, queries.of(player, today));
    }
}
