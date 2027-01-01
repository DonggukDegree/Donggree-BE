package com.donggree.transcript.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Transcript 모듈 에러 코드.
 */
@Getter
@AllArgsConstructor
public enum TranscriptErrorCode implements BaseErrorCode {
    PDF_PARSING_FAILED(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_1", "PDF 파싱에 실패했습니다."),

    INVALID_PDF_FILE(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_2", "유효하지 않은 PDF 파일입니다."),

    TRANSCRIPT_NOT_FOUND(HttpStatus.NOT_FOUND, "TRANSCRIPT404_1", "성적표를 찾을 수 없습니다."),

    DEPARTMENT_NOT_FOUND(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_3", "PDF에 기재된 학과가 등록되어 있지 않습니다."),

    INVALID_COURSE_DATA(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_4", "유효하지 않은 이수구분 또는 성적 값입니다."),

    PDF_FILE_REQUIRED(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_5", "성적표 PDF 파일이 필요합니다."),

    INVALID_RECORD_SELECTION(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_7", "수강 기록이 일치하지 않아요. 새로고침 후 다시 확인해 주세요."),

    REPORT_DEPARTMENT_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "TRANSCRIPT400_6", "선택할 수 없는 학과입니다."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;
}
