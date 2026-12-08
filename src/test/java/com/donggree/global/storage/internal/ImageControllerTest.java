package com.donggree.global.storage.internal;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.storage.ImageStorage;
import com.donggree.global.support.RestDocsSupport;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;

class ImageControllerTest extends RestDocsSupport {

    private static final String KEY = "club/banners/3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp";

    private final ImageStorage storage = Mockito.mock(ImageStorage.class);

    @Override
    protected Object initController() {
        return new ImageController(storage);
    }

    @Test
    void 폴더가_붙은_키의_이미지를_오래_캐시하도록_내려준다() throws Exception {
        given(storage.load(KEY)).willReturn(Optional.of(new byte[] {1, 2, 3}));

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/images/" + KEY))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/webp"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andDo(document("image-download"));
    }

    @Test
    void 없는_이미지와_형식이_틀린_키는_404다() throws Exception {
        given(storage.load(KEY)).willReturn(Optional.empty());

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/images/" + KEY))
                .andExpect(status().isNotFound());
    }

    @Test
    void 형식이_틀린_키는_저장소를_조회하지_않는다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/images/club/evil.webp"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(storage);
    }
}
