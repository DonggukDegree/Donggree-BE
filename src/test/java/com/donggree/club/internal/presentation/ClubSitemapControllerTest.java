package com.donggree.club.internal.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.headers.HeaderDocumentation.headerWithName;
import static org.springframework.restdocs.headers.HeaderDocumentation.responseHeaders;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.club.internal.application.ClubQueryService;
import com.donggree.club.internal.application.readmodel.ClubSitemapEntryReadModel;
import com.donggree.global.support.RestDocsSupport;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;

class ClubSitemapControllerTest extends RestDocsSupport {

    private final ClubQueryService clubQueryService = Mockito.mock(ClubQueryService.class);

    @Override
    protected Object initController() {
        return new ClubSitemapController(clubQueryService, "https://donggree.site/");
    }

    @Test
    void 동아리별_주소를_사이트맵_XML로_반환한다() throws Exception {
        given(clubQueryService.getSitemapEntries())
                .willReturn(List.of(
                        new ClubSitemapEntryReadModel(1L, LocalDateTime.of(2026, 12, 1, 9, 0)),
                        new ClubSitemapEntryReadModel(4L, null)));

        String body = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/sitemap/clubs.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(header().string("Cache-Control", "max-age=3600, public"))
                .andDo(document(
                        "club-sitemap",
                        responseHeaders(
                                headerWithName("Content-Type").description("application/xml;charset=UTF-8"),
                                headerWithName("Cache-Control").description("공개 캐시 1시간"))))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body)
                .isEqualTo("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                        + "  <url><loc>https://donggree.site/clubs/1</loc><lastmod>2026-12-01</lastmod></url>\n"
                        + "  <url><loc>https://donggree.site/clubs/4</loc></url>\n"
                        + "</urlset>\n");
    }
}
