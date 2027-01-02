package vn.ute.utecommerce;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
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
import vn.ute.utecommerce.service.CommerceService;
import vn.ute.utecommerce.service.LicenseCryptoService;

@SpringBootTest
class PaymentLicenseDownloadTests {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LicenseCryptoService licenseCrypto;

    @Autowired
    private CommerceService commerce;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        this.mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String loginJwt(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "Demo@123"))))
            .andExpect(status().isOk())
            .andReturn();
        Map<String, Object> body = objectMapper.readValue(result.getResponse().getContentAsString(), new TypeReference<>() {});
        return String.valueOf(body.get("accessToken"));
    }

    @Test
    void sepayWebhookRejectsMissingOrInvalidApiKey() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
            "id", 99999999,
            "transferType", "in",
            "accountNumber", "000000000000",
            "transferAmount", 199000,
            "code", "UTE000000000001"
        ));

        mvc.perform(post("/api/payment/sepay-webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Apikey wrong-secret-key")
                .content(payload))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void ed25519LicensePublicKeyAndVerifyEndpointWork() throws Exception {
        // 1. Public key endpoint returns Ed25519 metadata
        mvc.perform(get("/api/licenses/public-key"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.algorithm").value("Ed25519"))
            .andExpect(jsonPath("$.keyId").isNotEmpty())
            .andExpect(jsonPath("$.publicKey").isNotEmpty());

        // 2. Cryptographic Ed25519 sign + verify & AES-GCM encrypt + decrypt round-trip
        String samplePayload = "UTECommerce-License\norder=UTE-TEST-UNIT\nkey_id=" + licenseCrypto.keyId();
        String sig = licenseCrypto.sign(samplePayload);
        assertTrue(licenseCrypto.verify(samplePayload, sig));
        assertFalse(licenseCrypto.verify(samplePayload + "-tampered", sig));
        String encrypted = licenseCrypto.encryptLicenseKey("UTE-UNIT-SAMPLE-KEY");
        assertEquals("UTE-UNIT-SAMPLE-KEY", licenseCrypto.decryptLicenseKey(encrypted));

        // 3. Public verify API rejects invalid key
        mvc.perform(post("/api/licenses/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("licenseKey", "UTE-INVALID-0000"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false));

        // 4. Public verify API accepts buyer's real issued active license
        List<Map<String, Object>> buyerLicenses = commerce.licenses("buyer@utecommerce.local");
        assertFalse(buyerLicenses.isEmpty(), "Expected seeded/purchased license for demo buyer");
        String realKey = String.valueOf(buyerLicenses.getFirst().get("license_key"));
        mvc.perform(post("/api/licenses/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("licenseKey", realKey))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void downloadRequiresValidOwnerAndServesRealZipArchive() throws Exception {
        List<Map<String, Object>> buyerLicenses = commerce.licenses("buyer@utecommerce.local");
        assertFalse(buyerLicenses.isEmpty());
        long licenseId = ((Number) buyerLicenses.getFirst().get("id")).longValue();

        // 1. Anonymous user is rejected
        int anonStatus = mvc.perform(get("/licenses/" + licenseId + "/download"))
            .andReturn().getResponse().getStatus();
        assertTrue(anonStatus == 401 || anonStatus == 302);

        // 2. Different authenticated user cannot download buyer's license
        String otherJwt = loginJwt("affiliate@utecommerce.local");
        MvcResult otherRes = mvc.perform(get("/licenses/" + licenseId + "/download")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherJwt))
            .andReturn();
        assertTrue(otherRes.getResponse().getStatus() != 200, "Non-owner must not receive HTTP 200 ZIP");

        // 3. Valid owner receives HTTP 200 application/zip starting with PK magic bytes
        String buyerJwt = loginJwt("buyer@utecommerce.local");
        MvcResult ownerRes = mvc.perform(get("/licenses/" + licenseId + "/download")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerJwt))
            .andExpect(status().isOk())
            .andReturn();
        String contentType = ownerRes.getResponse().getContentType();
        assertNotNull(contentType);
        assertTrue(contentType.contains("application/zip"));
        byte[] zipBytes = ownerRes.getResponse().getContentAsByteArray();
        assertTrue(zipBytes.length > 100);
        assertEquals('P', (char) zipBytes[0]);
        assertEquals('K', (char) zipBytes[1]);
    }
}
