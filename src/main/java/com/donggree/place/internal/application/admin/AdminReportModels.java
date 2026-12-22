package com.donggree.place.internal.application.admin;

import com.donggree.place.internal.domain.MenuItem;
import com.donggree.place.internal.domain.enums.PlaceCategory;
import com.donggree.place.internal.domain.enums.PlaceReportReason;
import com.donggree.place.internal.domain.enums.PlaceReportStatus;
import com.donggree.place.internal.domain.enums.PlaceReviewStatus;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import com.donggree.place.internal.domain.enums.PlaceSubCategory;
import com.donggree.place.internal.domain.enums.PlaceTag;
import com.donggree.place.internal.domain.enums.ReviewReportReason;
import com.donggree.user.MemberSuspensionRecord;
import java.time.LocalDateTime;
import java.util.List;

/** 관리자 통합 신고 대시보드 읽기 모델 모음. 회원 행(AdminMemberSummary)이 null이면 탈퇴한 회원이다. */
public final class AdminReportModels {

    private AdminReportModels() {}

    public record Page<T>(List<T> items, long totalCount, int page, int size) {}

    public record PlaceReportItem(
            Long reportId,
            PlaceReportReason reason,
            String description,
            PlaceReportStatus status,
            LocalDateTime createdAt,
            LocalDateTime processedAt,
            AdminMemberSummary reporter,
            Long placeId,
            String placeName,
            PlaceCategory category,
            PlaceStatus placeStatus,
            long pendingCount) {}

    public record ReviewReportItem(
            Long reportId,
            ReviewReportReason reason,
            String description,
            PlaceReportStatus status,
            LocalDateTime createdAt,
            LocalDateTime processedAt,
            AdminMemberSummary reporter,
            Long reviewId,
            int rating,
            String content,
            PlaceReviewStatus reviewStatus,
            boolean reviewDeleted,
            AdminMemberSummary author,
            Long placeId,
            String placeName,
            long pendingCount) {}

    /** 장소 신고 상세. 같은 장소의 신고 전체와 최근 수정 이력(수정자 포함)을 함께 본다. */
    public record PlaceReportDetail(
            PlaceReportItem report,
            PlaceSnapshot place,
            AdminMemberSummary registrant,
            List<EditHistoryItem> editHistories,
            List<PlaceReportItem> placeReports) {}

    /**
     * 관리자 장소 상세. 숨긴 장소도 본다. 신고 상세와 같은 방식으로 최근 수정 이력과 이 장소의 신고 전체(최신순)를 함께 담는다.
     *
     * @param registrant        최초 등록자 회원 행. 탈퇴·연결이 끊기면 null
     * @param reviewCount       작성자가 지운 리뷰를 뺀 리뷰 수(숨긴 리뷰 포함)
     * @param hiddenReviewCount 그중 숨긴 리뷰 수
     * @param averageRating     사용자에게 보이는 리뷰(숨김·삭제 제외)의 소수 첫째 자리 평균. 없으면 null
     * @param totalReportCount  상태와 관계없는 이 장소의 신고 수
     */
    public record PlaceDetail(
            PlaceSnapshot place,
            double latitude,
            double longitude,
            AdminMemberSummary registrant,
            long reviewCount,
            long hiddenReviewCount,
            Double averageRating,
            long pendingReportCount,
            long totalReportCount,
            List<EditHistoryItem> editHistories,
            List<PlaceReportItem> placeReports) {}

    public record PlaceSnapshot(
            Long id,
            String name,
            PlaceCategory category,
            PlaceSubCategory subCategory,
            PlaceStatus status,
            String businessHours,
            String description,
            List<MenuItem> menus,
            List<PlaceTag> tags,
            LocalDateTime createdAt,
            LocalDateTime infoUpdatedAt) {}

    public record InfoSnapshot(String businessHours, String description, List<MenuItem> menus, List<PlaceTag> tags) {}

    public record EditHistoryItem(
            Long historyId,
            AdminMemberSummary editor,
            LocalDateTime editedAt,
            InfoSnapshot before,
            InfoSnapshot after) {}

    /** 리뷰 신고 상세. 같은 리뷰의 신고 전체를 함께 본다. */
    public record ReviewReportDetail(ReviewReportItem report, List<ReviewReportItem> reviewReports) {}

    /**
     * 회원 상세. 받은 신고는 그 회원 리뷰에 들어온 신고 수와, 장소 신고 처리로 정지된 횟수를 더한다.
     *
     * @param role          회원 역할(memberType과 같은 값, 기존 응답 호환용)
     * @param memberType    회원 유형. STUDENT·STAFF·EXTERNAL·SUPER_ADMIN
     * @param staffApproved 관리자 승인을 받은 교직원인지. 승인 대기 교직원은 memberType=STAFF, staffApproved=false
     * @param registeredPlaceCount 이 회원이 등록한 장소 수(상태 무관)
     * @param reviewCount   이 회원이 쓴 리뷰 수(작성자가 지운 리뷰 제외, 숨긴 리뷰 포함)
     * @param schoolEmailVerified 학교 이메일 인증을 마쳤는지
     * @param staffDepartment 교직원이 직접 적은 담당 학과. 교직원이 아니거나 적지 않았으면 null
     */
    public record MemberDetail(
            AdminMemberSummary member,
            String role,
            String memberType,
            boolean staffApproved,
            LocalDateTime joinedAt,
            long receivedReviewReportCount,
            long placeReportSuspensionCount,
            long receivedReportCount,
            List<MemberSuspensionRecord> suspensions,
            long registeredPlaceCount,
            long reviewCount,
            boolean schoolEmailVerified,
            String staffDepartment) {}

    /**
     * 회원 검색 한 행.
     *
     * @param memberType    회원 유형. STUDENT·STAFF·EXTERNAL·SUPER_ADMIN
     * @param staffApproved 관리자 승인을 받은 교직원인지
     * @param staffDepartment 교직원이 직접 적은 담당 학과. 교직원이 아니거나 적지 않았으면 null
     */
    public record MemberRow(
            AdminMemberSummary member,
            long receivedReportCount,
            String memberType,
            boolean staffApproved,
            String staffDepartment) {}

    /** 관리자 장소 목록 한 행. registrant가 null이면 탈퇴한 회원이다. */
    public record PlaceRow(
            Long placeId,
            String name,
            PlaceCategory category,
            PlaceSubCategory subCategory,
            PlaceStatus status,
            long pendingReportCount,
            AdminMemberSummary registrant,
            LocalDateTime createdAt) {}

    /** 관리자 리뷰 목록 한 행. 관리자는 숨긴·지운 리뷰도 본문까지 본다. author가 null이면 탈퇴한 회원이다. */
    public record ReviewRow(
            Long reviewId,
            Long placeId,
            String placeName,
            int rating,
            String content,
            PlaceReviewStatus status,
            boolean deleted,
            long pendingReportCount,
            AdminMemberSummary author,
            LocalDateTime createdAt) {}
}
