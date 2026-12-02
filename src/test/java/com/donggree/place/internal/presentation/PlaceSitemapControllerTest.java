package com.donggree.place.internal.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.responseHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.support.RestDocsSupport;
import com.donggree.place.internal.application.PlaceQueryService;
import com.donggree.place.internal.application.readmodel.PlaceSitemapEntryReadModel;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;

class PlaceSitemapControllerTest extends RestDocsSupport {

    private final PlaceQueryService placeQueryService = Mockito.mock(PlaceQueryService.class);

    @Override
    protected Object initController() {
        return new PlaceSitemapController(placeQueryService, "https://donggree.site/");
    }

    @Test
    void 숨기지_않은_장소의_사이트맵을_XML로_반환한다() throws Exception {
        given(placeQueryService.getSitemapEntries())
                .willReturn(List.of(
                        new PlaceSitemapEntryReadModel(1L, LocalDateTime.of(2026, 11, 12, 18, 0)),
                        new PlaceSitemapEntryReadModel(3L, LocalDateTime.of(2026, 11, 30, 23, 10))));

        String body = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/sitemap/places.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(header().string("Cache-Control", "max-age=3600, public"))
                .andDo(document(
                        "place-sitemap",
                        responseHeaders(
                                headerWithName("Content-Type").description("application/xml;charset=UTF-8"),
                                headerWithName("Cache-Control").description("공개 캐시 1시간"))))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body)
                .isEqualTo("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                        + "  <url><loc>https://donggree.site/map/places/1</loc><lastmod>2026-11-12</lastmod></url>\n"
                        + "  <url><loc>https://donggree.site/map/places/3</loc><lastmod>2026-11-30</lastmod></url>\n"
                        + "</urlset>\n");
    }

    @Test
    void 장소가_없으면_빈_urlset을_반환한다() throws Exception {
        given(placeQueryService.getSitemapEntries()).willReturn(List.of());

        String body = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/sitemap/places.xml"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body).contains("<urlset").doesNotContain("<url>");
    }

    @Test
    void 사이트_주소_설정이_비어_있으면_기본_주소를_쓰고_끝의_슬래시는_뺀다() {
        assertThat(PlaceSitemapController.normalize(null)).isEqualTo("https://donggree.site");
        assertThat(PlaceSitemapController.normalize(" ")).isEqualTo("https://donggree.site");
        assertThat(PlaceSitemapController.normalize(" https://dev.donggree.site// "))
                .isEqualTo("https://dev.donggree.site");
    }
}
