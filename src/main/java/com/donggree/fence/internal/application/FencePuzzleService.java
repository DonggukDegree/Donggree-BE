package com.donggree.fence.internal.application;

import com.donggree.fence.internal.application.command.FenceHintCommand;
import com.donggree.fence.internal.application.exception.FenceErrorCode;
import com.donggree.fence.internal.application.readmodel.FenceHintReadModel;
import com.donggree.fence.internal.application.readmodel.FencePuzzleReadModel;
import com.donggree.fence.internal.domain.FenceGenerator;
import com.donggree.fence.internal.domain.FenceGrid;
import com.donggree.fence.internal.domain.FenceHints;
import com.donggree.fence.internal.domain.FencePuzzle;
import com.donggree.global.apiPayload.exception.GeneralException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/**
 * 판 발급과 힌트. 로그인 없이도 쓸 수 있고 DB를 쓰지 않는다.
 *
 * <p>판 하나는 10×10도 수십 ms면 만들어지므로 미리 쌓아 두지 않고 요청마다 만든다. 동시에 만드는 수만 제한해 몰린 요청이 CPU를 독차지하지 않게 한다.
 */
@Service
public class FencePuzzleService {
    public static final int MAX_HINTS = 3;

    private final FenceClock clock;
    private final FenceTicketCodec codec;
    private final FenceTicketLedger ledger;
    private final FenceGenerator generator = new FenceGenerator();
    private final SecureRandom seeds = new SecureRandom();
    private final Semaphore generating =
            new Semaphore(Math.max(2, Runtime.getRuntime().availableProcessors()));

    public FencePuzzleService(FenceClock clock, FenceTicketCodec codec, FenceTicketLedger ledger) {
        this.clock = clock;
        this.codec = codec;
        this.ledger = ledger;
    }

    public FencePuzzleReadModel issue(int size) {
        if (!FenceGrid.SIZES.contains(size)) throw new GeneralException(FenceErrorCode.INVALID_SIZE);
        var puzzle = generateLimited(size);
        var ticket = new FenceTicket(UUID.randomUUID(), clock.now(), puzzle);
        var clues =
                Arrays.stream(puzzle.clues()).mapToObj(c -> c < 0 ? null : c).toList();
        return new FencePuzzleReadModel(size, clues, codec.encode(ticket), MAX_HINTS);
    }

    public FenceHintReadModel hint(FenceHintCommand command) {
        var ticket = open(command.token());
        byte[] state = FenceStates.parse(command.state(), ticket.puzzle().size());
        var hint = FenceHints.next(ticket.puzzle(), state);
        if (hint == null) throw new GeneralException(FenceErrorCode.INVALID_STATE);
        int used =
                ledger.useHint(ticket.puzzleId(), MAX_HINTS, ticket.issuedAt().plus(FenceTicket.VALIDITY));
        if (used < 0) throw new GeneralException(FenceErrorCode.HINT_LIMIT);
        return new FenceHintReadModel(hint.edge(), hint.kind().name(), used, MAX_HINTS - used);
    }

    /** 토큰을 풀고 유효기간을 확인한다. 완성 처리에서도 같은 기준을 쓴다. */
    FenceTicket open(String token) {
        var ticket = codec.decode(token).orElseThrow(() -> new GeneralException(FenceErrorCode.INVALID_PUZZLE));
        if (ticket.expiredAt(clock.now())) throw new GeneralException(FenceErrorCode.EXPIRED);
        return ticket;
    }

    private FencePuzzle generateLimited(int size) {
        boolean acquired = false;
        try {
            acquired = generating.tryAcquire(3, TimeUnit.SECONDS);
            if (!acquired) throw new GeneralException(FenceErrorCode.BUSY);
            return generator.generate(size, new SplittableRandom(seeds.nextLong()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeneralException(FenceErrorCode.BUSY);
        } finally {
            if (acquired) generating.release();
        }
    }
}
