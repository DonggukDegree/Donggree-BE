package com.donggree.commute.internal.application;

import com.donggree.commute.internal.application.exception.CommuteErrorCode;
import com.donggree.commute.internal.application.readmodel.EscalatorReadModel;
import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorReport;
import com.donggree.commute.internal.domain.EscalatorReportRepository;
import com.donggree.commute.internal.domain.EscalatorStatus;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.UserLookupService;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 에스컬레이터 상태 조회와 제보. 제보는 학교 구성원으로 확인된 회원만 하고, 누가 했는지는 응답에 넣지 않는다. */
@Service
@RequiredArgsConstructor
public class EscalatorService {

    private final EscalatorReportRepository reportRepository;
    private final OfficialEscalatorBoard officialBoard;
    private final UserLookupService userLookupService;
    private final CommuteClock clock;

    @Transactional(readOnly = true)
    public List<EscalatorReadModel> getEscalators(Long memberId) {
        List<EscalatorReport> recent = reportRepository.findByReportedAtAfterOrderByReportedAtDesc(
                clock.now().minus(EscalatorStatus.REPORT_WINDOW));
        return Arrays.stream(Escalator.values())
                .map(escalator -> {
                    List<EscalatorReport> reports = recent.stream()
                            .filter(report -> report.getKey().getEscalator() == escalator)
                            .toList();
                    Boolean mine = reports.stream()
                            .filter(report -> report.getKey().getMemberId().equals(memberId))
                            .findFirst()
                            .map(EscalatorReport::isStopped)
                            .orElse(null);
                    return new EscalatorReadModel(
                            escalator, EscalatorStatus.of(reports, officialBoard.find(escalator)), mine);
                })
                .toList();
    }

    @Transactional
    public List<EscalatorReadModel> report(Long memberId, Escalator escalator, boolean stopped) {
        if (!userLookupService.findWriteAccess(memberId).allowed()) {
            throw new GeneralException(CommuteErrorCode.REPORT_NOT_ALLOWED);
        }
        reportRepository.upsert(memberId, escalator.name(), stopped, clock.now());
        return getEscalators(memberId);
    }

    @Transactional
    public void deleteReportsOfMember(Long memberId) {
        reportRepository.deleteByMember(memberId);
    }

    /** 지금 상태에 쓰지 않는 제보는 남기지 않는다. */
    @Transactional
    public int deleteExpired() {
        return reportRepository.deleteReportedBefore(clock.now().minus(EscalatorStatus.REPORT_WINDOW));
    }
}
