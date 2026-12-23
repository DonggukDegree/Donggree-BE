package com.donggree.commute.internal.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 에스컬레이터 한 곳의 지금 상태. 최근 제보가 있으면 제보를, 없으면 공식 데이터를 따른다.
 *
 * @param stopped      멈췄으면 true, 운행 중이면 false, 알 수 없으면 null
 * @param source       판단 근거
 * @param stoppedCount 최근에 멈췄다고 알려준 회원 수
 * @param runningCount 최근에 운행 중이라고 알려준 회원 수
 * @param updatedAt    마지막 제보 시각 또는 공식 데이터를 받은 시각
 */
public record EscalatorStatus(
        Boolean stopped, Source source, int stoppedCount, int runningCount, LocalDateTime updatedAt) {

    /** 이 시간이 지난 제보는 지금 상태로 보지 않는다. */
    public static final Duration REPORT_WINDOW = Duration.ofHours(3);

    /** 한 명이 잘못 눌러도 바로 뒤집히지 않도록 최근 제보 3건 중 많은 쪽을 따른다. */
    private static final int DECIDING_REPORTS = 3;

    public enum Source {
        REPORT,
        OFFICIAL,
        NONE
    }

    /**
     * @param reports  한 곳의 최근 제보(최신순)
     * @param official 공식 데이터. 없으면 null
     */
    public static EscalatorStatus of(List<EscalatorReport> reports, OfficialStatus official) {
        if (reports.isEmpty()) {
            return official == null
                    ? new EscalatorStatus(null, Source.NONE, 0, 0, null)
                    : new EscalatorStatus(official.stopped(), Source.OFFICIAL, 0, 0, official.fetchedAt());
        }
        EscalatorReport latest = reports.getFirst();
        List<EscalatorReport> deciding =
                reports.stream().limit(DECIDING_REPORTS).toList();
        long stoppedVotes = deciding.stream().filter(EscalatorReport::isStopped).count();
        long runningVotes = deciding.size() - stoppedVotes;
        boolean stopped = stoppedVotes == runningVotes ? latest.isStopped() : stoppedVotes > runningVotes;
        int stoppedCount =
                (int) reports.stream().filter(EscalatorReport::isStopped).count();
        return new EscalatorStatus(
                stopped, Source.REPORT, stoppedCount, reports.size() - stoppedCount, latest.getReportedAt());
    }

    /** 서울교통공사가 공개한 상태. 한 출구에 여러 대면 한 대라도 멈췄을 때 멈춤으로 본다. */
    public record OfficialStatus(boolean stopped, LocalDateTime fetchedAt) {}
}
