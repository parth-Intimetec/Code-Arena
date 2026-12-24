package com.codearena.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codearena.contracts.ApiRoutes;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaticWebUiIntegrationTest {

    private static final List<String> PUBLIC_WEB_ASSETS =
            List.of(
                    "/",
                    "/index.html",
                    "/favicon.svg",
                    "/css/tokens.css",
                    "/css/layout.css",
                    "/css/components.css",
                    "/js/icons.js",
                    "/js/api.js",
                    "/js/store.js",
                    "/js/router.js",
                    "/js/auth-view.js",
                    "/js/problems-home.js",
                    "/js/confirm-modal.js",
                    "/js/catalog-drawer.js",
                    "/js/command-palette.js",
                    "/js/editor.js",
                    "/js/coach-panel.js",
                    "/js/results-panel.js",
                    "/js/insights-view.js",
                    "/js/studio-view.js",
                    "/js/app.js");

    @Autowired private MockMvc mockMvc;

    @Test
    void permitsPublicStaticWebUiAssetsWhileKeepingRemovedPwaAndApiProtected() throws Exception {
        for (String path : PUBLIC_WEB_ASSETS) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }
        mockMvc.perform(get("/manifest.webmanifest")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/sw.js")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.PROBLEMS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.SUBMISSIONS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.ADMIN_USERS)).andExpect(status().isUnauthorized());
    }
}
