package com.donggree.club.internal.application;

import com.donggree.club.internal.domain.ClubImage;
import com.donggree.global.storage.ImageUrls;
import org.springframework.stereotype.Component;

/** 동아리·배너 사진 주소. 공용 이미지 공개 주소(app.image.public-url) 뒤에 저장 키를 붙인다. */
@Component
public class ClubImageUrls {

    private final ImageUrls imageUrls;

    public ClubImageUrls(ImageUrls imageUrls) {
        this.imageUrls = imageUrls;
    }

    public String of(ClubImage image) {
        return imageUrls.of(image.getStoredName());
    }
}
