package com.donggree.curriculum;

/** 공학인증 학과 학생의 과정. 과정을 나누지 않는 학과에는 쓰지 않는다. 선언 순서대로 선택지에 보인다. */
public enum StudentTrack {
    ADVANCED,
    GENERAL;

    /** 성적표의 공학인증심화대상 여부를 과정으로 바꾼다. */
    public static StudentTrack of(boolean engineeringCertified) {
        return engineeringCertified ? ADVANCED : GENERAL;
    }
}
