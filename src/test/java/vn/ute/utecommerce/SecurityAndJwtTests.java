package vn.ute.utecommerce;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
class SecurityAndJwtTests {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private vn.ute.utecommerce.service.CatalogMarketingService catalog;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        this.mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String loginJwt(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.accessToken", notNullValue()))
            .andReturn();
        Map<String, Object> body = objectMapper.readValue(result.getResponse().getContentAsString(), new TypeReference<>() {});
        return String.valueOf(body.get("accessToken"));
    }

    @Test
    void jwtLoginAndMeSucceedsForValidUser() throws Exception {
        String token = loginJwt("buyer@utecommerce.local", "Demo@123");
        assertEquals(3, token.split("\\.").length);

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("buyer@utecommerce.local"))
            .andExpect(jsonPath("$.roles", hasItem("ROLE_CUSTOMER")));
    }

    @Test
    void jwtLoginRejectsInvalidCredentialsAndInvalidBearerToken() throws Exception {
        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "buyer@utecommerce.local", "password", "WrongPass"))))
            .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacEnforcesRoleBoundariesAcrossAllFiveRoles() throws Exception {
        // GUEST cannot open protected pages
        int guestCartStatus = mvc.perform(get("/cart")).andReturn().getResponse().getStatus();
        assertTrue(guestCartStatus == 302 || guestCartStatus == 401);

        // CUSTOMER allowed /cart, blocked from /author/** and /admin/**
        String buyerJwt = loginJwt("buyer@utecommerce.local", "Demo@123");
        mvc.perform(get("/cart").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerJwt))
            .andExpect(status().isOk());
        mvc.perform(get("/author/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerJwt))
            .andExpect(status().isForbidden());
        mvc.perform(get("/admin/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerJwt))
            .andExpect(status().isForbidden());

        // AUTHOR allowed /author/products & /author/orders, blocked from /admin/**
        String authorJwt = loginJwt("author@utecommerce.local", "Demo@123");
        mvc.perform(get("/author/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + authorJwt))
            .andExpect(status().isOk());
        mvc.perform(get("/author/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + authorJwt))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + authorJwt))
            .andExpect(status().isForbidden());

        // AFFILIATE allowed /affiliate, blocked from /admin/**
        String affJwt = loginJwt("affiliate@utecommerce.local", "Demo@123");
        mvc.perform(get("/affiliate").header(HttpHeaders.AUTHORIZATION, "Bearer " + affJwt))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + affJwt))
            .andExpect(status().isForbidden());

        // ADMIN allowed /admin/dashboard and /admin/api/dashboard
        String adminJwt = loginJwt("admin@utecommerce.local", "Demo@123");
        mvc.perform(get("/admin/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/api/dashboard").param("origin", "LIVE")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.revenue", notNullValue()))
            .andExpect(jsonPath("$.downloads", notNullValue()))
            .andExpect(jsonPath("$.leads", notNullValue()));
    }

    @Test
    void thymeleafFormLoginRemainsFunctionalAlongsideJwt() throws Exception {
        mvc.perform(post("/login")
                .with(csrf())
                .param("username", "buyer@utecommerce.local")
                .param("password", "Demo@123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/"));

        mvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(result -> assertTrue(result.getResponse().getContentAsString().contains("UTECommerce")));
    }

    @Test
    void anonymousProductDetailInitializesCsrfWithoutDisablingProtection() throws Exception {
        MvcResult page = mvc.perform(get("/products/free-icon-starter-pack"))
            .andExpect(status().isOk())
            .andReturn();
        String html = page.getResponse().getContentAsString();
        assertTrue(html.contains("name=\"_csrf\""), "Free product page must render CSRF hidden input");
        assertTrue(html.contains("</html>"), "Free product page must render completely without truncation");
        assertTrue(page.getRequest().getSession(false) != null, "CSRF token should be backed by session before response commits");

        // Submitting POST /free/claim without CSRF token must still be rejected with 403
        mvc.perform(post("/free/claim")
                .param("productId", "2")
                .param("email", "csrf-check@utecommerce.local"))
            .andExpect(status().isForbidden());
    }

    @Test
    void sitemapIncludesAllApprovedPublicProducts() throws Exception {
        int expectedApproved = catalog.countProducts(null, null);
        assertTrue(expectedApproved > 20, "Test dataset should exceed legacy 20-item sitemap limit");

        MvcResult res = mvc.perform(get("/sitemap.xml"))
            .andExpect(status().isOk())
            .andReturn();
        String xml = res.getResponse().getContentAsString();
        int locCount = xml.split("<loc>", -1).length - 1;
        assertEquals(expectedApproved + 2, locCount, "Sitemap must contain / + /explore + all approved products");
        assertTrue(xml.contains("/products/free-icon-starter-pack"));
        assertTrue(xml.contains("/products/starter-dashboard-kit"));
    }
}
