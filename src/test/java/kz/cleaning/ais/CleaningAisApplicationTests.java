package kz.cleaning.ais;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import kz.cleaning.ais.currency.CurrencyRateRepository;
import kz.cleaning.ais.user.Role;
import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:cleaning_ais_main;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
class CleaningAisApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CurrencyRateRepository currencyRateRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        currencyRateRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.save(new User("manager", passwordEncoder.encode("manager-pass"), "Руководитель", Role.MANAGER, null, true));
        userRepository.save(new User("cleaner", passwordEncoder.encode("cleaner-pass"), "Клинер", Role.CLEANER, new BigDecimal("1500.00"), true));
        userRepository.save(new User("inactive", passwordEncoder.encode("inactive-pass"), "Неактивный", Role.CLEANER, new BigDecimal("1000.00"), false));
    }

    @Test
    void contextLoadsAndFlywayMigrationsApplied() {
        assertThat(userRepository.count()).isEqualTo(3);
    }

    @Test
    void managerCanLogin() throws Exception {
        Csrf csrf = fetchCsrf();
        MvcResult login = login("manager", "manager-pass", csrf);
        assertThat(login.getResponse().getStatus()).isEqualTo(204);
        assertThat(login.getRequest().getSession(false)).isNotNull();
    }

    @Test
    void cleanerCanLogin() throws Exception {
        Csrf csrf = fetchCsrf();
        MvcResult login = login("cleaner", "cleaner-pass", csrf);
        assertThat(login.getResponse().getStatus()).isEqualTo(204);
        assertThat(login.getRequest().getSession(false)).isNotNull();
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        Csrf csrf = fetchCsrf();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "manager")
                        .param("password", "wrong")
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", is("Неверный логин или пароль")));
    }

    @Test
    void inactiveUserReturns401() throws Exception {
        Csrf csrf = fetchCsrf();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "inactive")
                        .param("password", "inactive-pass")
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error", notNullValue()));
    }

    @Test
    void guestMeReturns401Json() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void cleanerCannotAccessManagerCabinet() throws Exception {
        LoginSession cleaner = loginAs("cleaner", "cleaner-pass");
        mockMvc.perform(get("/manager").session(cleaner.session()))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerCannotAccessCleanerCabinet() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");
        mockMvc.perform(get("/cleaner").session(manager.session()))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutEndsSession() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");

        mockMvc.perform(get("/api/me").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login", is("manager")));

        Csrf csrf = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/auth/logout")
                        .session(manager.session())
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/me").session(manager.session()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullCsrfCycleAndForbiddenWithoutToken() throws Exception {
        Csrf csrf = fetchCsrf();

        // Without CSRF token -> 403
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "manager")
                        .param("password", "manager-pass")
                        .cookie(csrf.cookie))
                .andExpect(status().isForbidden());

        // With CSRF token -> 204
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "manager")
                        .param("password", "manager-pass")
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andExpect(status().isNoContent());
    }

    @Test
    void currencyRatesFlowAndHistory() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");

        // initial list
        mockMvc.perform(get("/api/currencies").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code", is("RUB")))
                .andExpect(jsonPath("$[0].base", is(true)))
                .andExpect(jsonPath("$[0].currentRubPerUnit", is(1)))
                .andExpect(jsonPath("$[1].code", is("USD")))
                .andExpect(jsonPath("$[1].rateSet", is(false)))
                .andExpect(jsonPath("$[1].currentRubPerUnit", nullValue()));

        // set USD rate
        Csrf csrf = fetchCsrfForSession(manager.session());
        MvcResult firstRateResult = mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 495.50000000}")
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode", is("USD")))
                .andExpect(jsonPath("$.rubPerUnit", is(closeTo(495.5, 0.0001))))
                .andExpect(jsonPath("$.changedByLogin", is("manager")))
                .andReturn();
        String firstEffectiveAt = objectMapper.readTree(firstRateResult.getResponse().getContentAsString())
                .get("effectiveAt").asText();
        assertThat(firstEffectiveAt).isNotBlank();
        // PostgreSQL TIMESTAMP stores microseconds only; API must not expose nanoseconds
        String firstFraction = firstEffectiveAt.contains(".")
                ? firstEffectiveAt.substring(firstEffectiveAt.indexOf('.') + 1) : "";
        assertThat(firstFraction.length()).as("effectiveAt fractional digits: " + firstEffectiveAt).isLessThanOrEqualTo(6);

        // list shows current rate with the same effectiveAt as the POST response
        MvcResult listAfterFirst = mockMvc.perform(get("/api/currencies").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].code", is("USD")))
                .andExpect(jsonPath("$[1].rateSet", is(true)))
                .andExpect(jsonPath("$[1].currentRubPerUnit", is(closeTo(495.5, 0.0001))))
                .andReturn();
        JsonNode usdInList = null;
        for (JsonNode item : objectMapper.readTree(listAfterFirst.getResponse().getContentAsString())) {
            if ("USD".equals(item.get("code").asText())) {
                usdInList = item;
            }
        }
        assertThat(usdInList).isNotNull();
        assertEquals(firstEffectiveAt, usdInList.get("effectiveAt").asText(),
                "effectiveAt in GET /api/currencies must match POST response");

        // history returns the same effectiveAt for the first rate
        MvcResult historyAfterFirst = mockMvc.perform(get("/api/currencies/USD/history").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].currencyCode", is("USD")))
                .andReturn();
        assertEquals(firstEffectiveAt,
                objectMapper.readTree(historyAfterFirst.getResponse().getContentAsString()).get(0).get("effectiveAt").asText(),
                "effectiveAt in history must match POST response");

        // set second rate and verify history order
        Csrf csrf2 = fetchCsrfForSession(manager.session());
        MvcResult secondRateResult = mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 500.00000000}")
                        .cookie(csrf2.cookie)
                        .header("X-XSRF-TOKEN", csrf2.token))
                .andExpect(status().isOk())
                .andReturn();
        String secondEffectiveAt = objectMapper.readTree(secondRateResult.getResponse().getContentAsString())
                .get("effectiveAt").asText();
        assertThat(secondEffectiveAt).isNotBlank();

        MvcResult historyAfterSecond = mockMvc.perform(get("/api/currencies/USD/history").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].rubPerUnit", is(closeTo(500.0, 0.0001))))
                .andExpect(jsonPath("$[1].rubPerUnit", is(closeTo(495.5, 0.0001))))
                .andReturn();
        JsonNode history = objectMapper.readTree(historyAfterSecond.getResponse().getContentAsString());
        assertEquals(secondEffectiveAt, history.get(0).get("effectiveAt").asText(),
                "effectiveAt of newest history record must match second POST response");
        assertEquals(firstEffectiveAt, history.get(1).get("effectiveAt").asText(),
                "effectiveAt of first rate in history must match first POST response");
    }

    @Test
    void invalidRatesAndRubProtectionAndCleanerForbidden() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");
        Csrf managerCsrf = fetchCsrfForSession(manager.session());

        // zero rate
        mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 0}")
                        .cookie(managerCsrf.cookie)
                        .header("X-XSRF-TOKEN", managerCsrf.token))
                .andExpect(status().isBadRequest());

        // negative rate
        Csrf managerCsrf2 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": -1}")
                        .cookie(managerCsrf2.cookie)
                        .header("X-XSRF-TOKEN", managerCsrf2.token))
                .andExpect(status().isBadRequest());

        // RUB cannot be changed
        Csrf managerCsrf3 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/RUB/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 2}")
                        .cookie(managerCsrf3.cookie)
                        .header("X-XSRF-TOKEN", managerCsrf3.token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("RUB")));

        // cleaner cannot set rate
        LoginSession cleaner = loginAs("cleaner", "cleaner-pass");
        Csrf cleanerCsrf = fetchCsrfForSession(cleaner.session());
        mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(cleaner.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 500}")
                        .cookie(cleanerCsrf.cookie)
                        .header("X-XSRF-TOKEN", cleanerCsrf.token))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidRateRequestsReturnClientErrorsAndCreateNoRates() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");

        // missing Content-Type (e.g. requests data={} without headers) -> 415 JSON
        Csrf csrf1 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/EUR/rates")
                        .session(manager.session())
                        .cookie(csrf1.cookie)
                        .header("X-XSRF-TOKEN", csrf1.token))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()));

        // malformed JSON body -> 400 JSON
        Csrf csrf2 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/EUR/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-valid-json")
                        .cookie(csrf2.cookie)
                        .header("X-XSRF-TOKEN", csrf2.token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()));

        // valid form-urlencoded but without rubPerUnit -> 400 JSON (not 415/500)
        Csrf csrf3 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/EUR/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .cookie(csrf3.cookie)
                        .header("X-XSRF-TOKEN", csrf3.token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()));

        // non-numeric form value rubPerUnit=abc -> 400 JSON (not 500)
        Csrf csrf4 = fetchCsrfForSession(manager.session());
        mockMvc.perform(post("/api/currencies/EUR/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("rubPerUnit", "abc")
                        .cookie(csrf4.cookie)
                        .header("X-XSRF-TOKEN", csrf4.token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()))
                .andExpect(jsonPath("$.error", containsString("rubPerUnit")));

        assertThat(currencyRateRepository.count()).isZero();
    }

    @Test
    void cleanerCanReadCurrenciesButNotHistory() throws Exception {
        LoginSession cleaner = loginAs("cleaner", "cleaner-pass");

        mockMvc.perform(get("/api/currencies").session(cleaner.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        mockMvc.perform(get("/api/currencies/USD/history").session(cleaner.session()))
                .andExpect(status().isForbidden());
    }

    private Csrf fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return new Csrf(cookie, cookie.getValue());
    }

    private Csrf fetchCsrfForSession(org.springframework.mock.web.MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return new Csrf(cookie, cookie.getValue());
    }

    private MvcResult login(String username, String password, Csrf csrf) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", password)
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andReturn();
    }

    private LoginSession loginAs(String username, String password) throws Exception {
        Csrf csrf = fetchCsrf();
        MvcResult result = login(username, password, csrf);
        assertThat(result.getResponse().getStatus()).as("login status for " + username).isEqualTo(204);
        org.springframework.mock.web.MockHttpSession session =
                (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return new LoginSession(session, csrf);
    }

    private record Csrf(Cookie cookie, String token) {
    }

    private record LoginSession(org.springframework.mock.web.MockHttpSession session, Csrf csrf) {
    }
}
