package com.donggree.transcript.internal.presentation.dto;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.transcript.internal.application.command.CourseRecordUpdateCommand;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.CourseRecordData;
import com.donggree.transcript.internal.domain.transcript.CourseRecordEdit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.Locale;

/** PATCH /api/users/me/reports. 삭제가 없는 새 화면도 deletedRecordIds에 빈 배열을 보낸다. */
public record CourseRecordUpdateRequest(
        @NotEmpty List<@NotNull @Valid CourseItem> courses, List<@NotNull @Positive Long> deletedRecordIds) {
    public CourseRecordUpdateCommand toCommand() {
        return new CourseRecordUpdateCommand(
                courses.stream().map(CourseItem::toEdit).toList(), deletedRecordIds);
    }

    public record CourseItem(
            @Positive Long recordId,
            @NotBlank String semester,
            @NotBlank String courseType,
            String areaName,
            @NotBlank @Pattern(regexp = "[A-Z0-9]{1,8}") String courseCode,
            @NotBlank String courseName,
            @NotNull @PositiveOrZero Integer credits,
            @NotBlank String grade,
            boolean retake) {
        private CourseRecordEdit toEdit() {
            try {
                return new CourseRecordEdit(
                        recordId,
                        new CourseRecordData(
                                semester,
                                courseType,
                                areaName == null || areaName.isBlank() ? null : areaName,
                                courseCode,
                                courseName,
                                credits,
                                Grade.fromValue(grade),
                                retake));
            } catch (IllegalArgumentException e) {
                throw new GeneralException(TranscriptErrorCode.INVALID_COURSE_DATA, e, "course_validation");
            }
        }

        public CourseItem {
            if (courseCode != null) courseCode = courseCode.trim().toUpperCase(Locale.ROOT);
        }
    }
}
