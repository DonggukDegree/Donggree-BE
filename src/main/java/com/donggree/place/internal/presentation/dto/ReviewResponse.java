package com.donggree.place.internal.presentation.dto;

import com.donggree.place.internal.application.readmodel.PlaceReviewReadModel;
import com.donggree.user.ProfileCharacter;
import java.time.LocalDateTime;

/**
 * 리뷰 한 건. 작성자 닉네임이 null이면 FE가 "탈퇴한 회원", 프로필 사진이 null이면 기본 아바타로 표시한다.
 * 목록의 숨긴 리뷰(hidden=true)는 별점·본문이 null이고 FE가 "신고되어 숨겨진 리뷰입니다."로 표시한다.
 */
public record ReviewResponse(
        Long id,
        Integer rating,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Author author,
        boolean mine,
        boolean hidden) {

    public static ReviewResponse from(PlaceReviewReadModel review) {
        return new ReviewResponse(
                review.id(),
                review.rating(),
                review.content(),
                review.createdAt(),
                review.updatedAt(),
                new Author(
                        review.authorNickname(),
                        review.authorProfileUrl(),
                        review.authorStaff(),
                        review.authorCharacter()),
                review.mine(),
                review.hidden());
    }

    /**
     * @param staff 승인된 교직원 작성자인지(교직원 배지). 탈퇴한 작성자는 false
     * @param character 학생 작성자의 프로필 캐릭터. 교직원은 null이고 staff로 구분하며, 탈퇴한 작성자는 null이고 기본 아바타로 표시한다
     */
    public record Author(String nickname, String profileUrl, boolean staff, ProfileCharacter character) {}
}
