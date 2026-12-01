package com.donggree.place.internal.presentation.swagger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "Place Sitemap", description = "검색 엔진용 동글맵 장소 사이트맵. 비로그인 공개")
public interface PlaceSitemapApi {

    @Operation(
            summary = "장소 사이트맵",
            description = "숨기지 않은 장소마다 FE 장소 주소(/map/places/{placeId})와 마지막 수정일을 sitemaps.org 형식 XML로 반환한다. "
                    + "Cache-Control max-age 1시간.")
    @ApiResponses({@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")})
    ResponseEntity<String> getPlaceSitemap();
}
