package com.donggree.graduation.internal.application.exception;

/** GRADUATION404_2 실패 응답의 result. 학과명·학번 등 개인 정보 없이 사유 코드만 담는다. */
public record ReportUnavailableResult(ReportUnavailableReason reason) {

    public static ReportUnavailableResult of(ReportUnavailableReason reason) {
        return new ReportUnavailableResult(reason);
    }
}
