package com.donggree.club.internal.domain.enums;

/**
 * 사진 쓰임과 저장 폴더. 동아리 사진은 동아리에 연결되지 않은 채 30일이 지나면, 배너 사진은 어느 배너에도 쓰이지 않은 채 30일이 지나면 정리한다.
 */
public enum ClubImagePurpose {
    CLUB("club/"),
    BANNER("club/banners/");

    private final String folder;

    ClubImagePurpose(String folder) {
        this.folder = folder;
    }

    /** 저장 키 앞에 붙는 폴더(예: club/banners/). */
    public String folder() {
        return folder;
    }
}
