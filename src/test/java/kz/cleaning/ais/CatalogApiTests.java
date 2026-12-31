package kz.cleaning.ais;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import kz.cleaning.ais.catalog.CleaningObjectRepository;
import kz.cleaning.ais.catalog.ClientRepository;
import kz.cleaning.ais.catalog.ContractRepository;
import kz.cleaning.ais.currency.CurrencyRateRepository;
import kz.cleaning.ais.shift.ShiftRepository;
import kz.cleaning.ais.shift.ShiftWorkerRepository;
import kz.cleaning.ais.user.Role;
import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:cleaning_ais_catalog;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
class CatalogApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CurrencyRateRepository currencyRateRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private CleaningObjectRepository cleaningObjectRepository;

    @Autowired
    private ShiftWorkerRepository shiftWorkerRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        for (String table : List.of("material_usage","materials","worker_rates","shift_reviews","shift_photos","shift_tasks","site_tasks","work_logs","shift_workers", "shifts", "cleaning_objects", "contracts", "clients", "currency_rates", "users")) {
            jdbcTemplate.execute("DELETE FROM " + table);
        }

        userRepository.save(new User("manager", passwordEncoder.encode("manager-pass"), "Руководитель", Role.MANAGER, null, true));
        userRepository.save(new User("cleaner", passwordEncoder.encode("cleaner-pass"), "Клинер", Role.CLEANER, new BigDecimal("1500.00"), true));
    }

    @Test
    void fullCatalogCycleAndRubEquivalent() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");

        MvcResult clientResult = mockMvc.perform(postJson(manager, "/api/manager/clients",
                        "{\"name\":\"  ООО Ромашка  \",\"phone\":\" +7 900 000 00 00 \",\"email\":\" info@example.org \"}"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("ООО Ромашка")))
                .andExpect(jsonPath("$.phone", is("+7 900 000 00 00")))
                .andExpect(jsonPath("$.email", is("info@example.org")))
                .andReturn();
        long clientId = idOf(clientResult);

        mockMvc.perform(get("/api/manager/clients").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) clientId)))
                .andExpect(jsonPath("$[0].name", is("ООО Ромашка")));

        mockMvc.perform(get("/api/manager/clients/" + clientId).session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("ООО Ромашка")));

        MvcResult contractResult = mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\" D-001 \",\"currencyCode\":\" usd \","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-12-31\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.number", is("D-001")))
                .andExpect(jsonPath("$.clientId", is((int) clientId)))
                .andExpect(jsonPath("$.clientName", is("ООО Ромашка")))
                .andExpect(jsonPath("$.currencyCode", is("USD")))
                .andExpect(jsonPath("$.currencySymbol", is("$")))
                .andExpect(jsonPath("$.startsOn", is("2026-01-01")))
                .andExpect(jsonPath("$.endsOn", is("2026-12-31")))
                .andExpect(jsonPath("$.objectCount", is(0)))
                .andReturn();
        long contractId = idOf(contractResult);

        mockMvc.perform(get("/api/manager/contracts").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].number", is("D-001")))
                .andExpect(jsonPath("$[0].currencySymbol", is("$")))
                .andExpect(jsonPath("$[0].objectCount", is(0)));

        MvcResult objectResult = mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\" Офис \",\"address\":\" ул. Абая 1 \","
                                + "\"areaSqm\":120.5,\"exitPrice\":150.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("Офис")))
                .andExpect(jsonPath("$.address", is("ул. Абая 1")))
                .andExpect(jsonPath("$.areaSqm", is(closeTo(120.5, 0.001))))
                .andExpect(jsonPath("$.contractId", is((int) contractId)))
                .andExpect(jsonPath("$.contractNumber", is("D-001")))
                .andExpect(jsonPath("$.contractStartsOn", is("2026-01-01")))
                .andExpect(jsonPath("$.contractEndsOn", is("2026-12-31")))
                .andExpect(jsonPath("$.clientId", is((int) clientId)))
                .andExpect(jsonPath("$.clientName", is("ООО Ромашка")))
                .andExpect(jsonPath("$.clientPhone", is("+7 900 000 00 00")))
                .andExpect(jsonPath("$.clientEmail", is("info@example.org")))
                .andExpect(jsonPath("$.currencyCode", is("USD")))
                .andExpect(jsonPath("$.currencySymbol", is("$")))
                .andExpect(jsonPath("$.exitPrice", is(closeTo(150.0, 0.001))))
                .andExpect(jsonPath("$.rateSet", is(false)))
                .andExpect(jsonPath("$.rubPerUnit", nullValue()))
                .andExpect(jsonPath("$.rubEquivalent", nullValue()))
                .andExpect(jsonPath("$.rateNote", is("Курс USD не задан — эквивалент в RUB недоступен")))
                .andExpect(jsonPath("$.rateEffectiveAt", nullValue()))
                .andReturn();
        long objectId = idOf(objectResult);

        mockMvc.perform(get("/api/manager/contracts/" + contractId).session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objectCount", is(1)));

        mockMvc.perform(get("/api/manager/objects").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) objectId)))
                .andExpect(jsonPath("$[0].rateSet", is(false)))
                .andExpect(jsonPath("$[0].rubEquivalent", nullValue()))
                .andExpect(jsonPath("$[0].rateNote", containsString("не задан")));

        // Set USD rate 500 RUB per USD
        Csrf rateCsrf = fetchCsrfForSession(manager.session());
        MvcResult rateResult = mockMvc.perform(post("/api/currencies/USD/rates")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rubPerUnit\": 500}")
                        .cookie(rateCsrf.cookie)
                        .header("X-XSRF-TOKEN", rateCsrf.token))
                .andExpect(status().isOk())
                .andReturn();
        String effectiveAt = objectMapper.readTree(rateResult.getResponse().getContentAsString())
                .get("effectiveAt").asText();

        MvcResult cardWithRate = mockMvc.perform(get("/api/manager/objects/" + objectId).session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rateSet", is(true)))
                .andExpect(jsonPath("$.rubPerUnit", is(closeTo(500.0, 0.0001))))
                .andExpect(jsonPath("$.rubEquivalent", is(closeTo(75000.0, 0.001))))
                .andExpect(jsonPath("$.rateNote", nullValue()))
                .andExpect(jsonPath("$.rateEffectiveAt", is(effectiveAt)))
                .andReturn();
        JsonNode cardNode = objectMapper.readTree(cardWithRate.getResponse().getContentAsString());
        assertThat(cardNode.get("rubEquivalent").decimalValue()).isEqualByComparingTo("75000.00");

        // Update client: blank phone becomes null and changes are visible in contract/object views
        mockMvc.perform(putJson(manager, "/api/manager/clients/" + clientId,
                        "{\"name\":\"ТОО Ромашка\",\"phone\":\"   \",\"email\":\"new@example.org\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("ТОО Ромашка")))
                .andExpect(jsonPath("$.phone", nullValue()))
                .andExpect(jsonPath("$.email", is("new@example.org")));

        // Update object: new price 200.50 USD => 100250.00 RUB, area removed
        mockMvc.perform(putJson(manager, "/api/manager/objects/" + objectId,
                        "{\"contractId\":" + contractId + ",\"name\":\"Офис 2\",\"address\":\"ул. Абая 2\","
                                + "\"areaSqm\":null,\"exitPrice\":200.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Офис 2")))
                .andExpect(jsonPath("$.areaSqm", nullValue()))
                .andExpect(jsonPath("$.exitPrice", is(closeTo(200.5, 0.001))))
                .andExpect(jsonPath("$.rubEquivalent", is(closeTo(100250.0, 0.001))))
                .andExpect(jsonPath("$.clientName", is("ТОО Ромашка")))
                .andExpect(jsonPath("$.clientPhone", nullValue()))
                .andExpect(jsonPath("$.clientEmail", is("new@example.org")));

        mockMvc.perform(get("/api/manager/objects").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Офис 2")))
                .andExpect(jsonPath("$[0].clientName", is("ТОО Ромашка")))
                .andExpect(jsonPath("$[0].rubEquivalent", is(closeTo(100250.0, 0.001))));

        mockMvc.perform(get("/api/manager/contracts").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].clientName", is("ТОО Ромашка")));

        // RUB contract: base currency, rateSet=true, rubPerUnit=1, equivalent equals exit price
        MvcResult rubContract = mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-RUB\",\"currencyCode\":\"RUB\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-06-30\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currencyCode", is("RUB")))
                .andExpect(jsonPath("$.currencySymbol", is("₽")))
                .andReturn();
        long rubContractId = idOf(rubContract);

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + rubContractId + ",\"name\":\"Склад\",\"address\":\"ул. Складская 5\",\"exitPrice\":5000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currencyCode", is("RUB")))
                .andExpect(jsonPath("$.rateSet", is(true)))
                .andExpect(jsonPath("$.rubPerUnit", is(1)))
                .andExpect(jsonPath("$.rubEquivalent", is(closeTo(5000.0, 0.001))))
                .andExpect(jsonPath("$.rateNote", nullValue()))
                .andExpect(jsonPath("$.rateEffectiveAt", nullValue()));
    }

    @Test
    void contractUpdateAndDuplicateNumberProtection() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");
        long clientId = createClient(manager, "Клиент А");
        long contract1 = createContract(manager, clientId, "D-001", "USD", "2026-01-01", "2026-12-31");
        long contract2 = createContract(manager, clientId, "D-002", "USD", "2026-01-01", "2026-12-31");
        long objectId = createObject(manager, contract1, "Объект", "Адрес", "100.00");

        mockMvc.perform(putJson(manager, "/api/manager/contracts/" + contract1,
                        "{\"clientId\":" + clientId + ",\"number\":\" D-001-A \",\"currencyCode\":\" eur \","
                                + "\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-03-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number", is("D-001-A")))
                .andExpect(jsonPath("$.currencyCode", is("EUR")))
                .andExpect(jsonPath("$.currencySymbol", is("€")))
                .andExpect(jsonPath("$.startsOn", is("2026-02-01")))
                .andExpect(jsonPath("$.endsOn", is("2026-03-01")))
                .andExpect(jsonPath("$.objectCount", is(1)));

        mockMvc.perform(get("/api/manager/objects/" + objectId).session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractNumber", is("D-001-A")))
                .andExpect(jsonPath("$.contractStartsOn", is("2026-02-01")))
                .andExpect(jsonPath("$.contractEndsOn", is("2026-03-01")))
                .andExpect(jsonPath("$.currencyCode", is("USD")))
                .andExpect(jsonPath("$.currencySymbol", is("$")))
                .andExpect(jsonPath("$.rateSet", is(false)))
                .andExpect(jsonPath("$.rateNote", containsString("USD")))
                .andExpect(jsonPath("$.rateNote", containsString("не задан")));

        // Duplicate number on PUT (other contract) -> 400
        mockMvc.perform(putJson(manager, "/api/manager/contracts/" + contract1,
                        "{\"clientId\":" + clientId + ",\"number\":\"D-002\",\"currencyCode\":\"EUR\","
                                + "\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-03-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", is("Договор с таким номером уже существует")));

        // Duplicate number on POST (with surrounding spaces) -> 400
        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\" D-002 \",\"currencyCode\":\"EUR\","
                                + "\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-03-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Договор с таким номером уже существует")));

        // Keeping own number on PUT is allowed
        mockMvc.perform(putJson(manager, "/api/manager/contracts/" + contract1,
                        "{\"clientId\":" + clientId + ",\"number\":\"D-001-A\",\"currencyCode\":\"EUR\","
                                + "\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-03-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number", is("D-001-A")));

        mockMvc.perform(get("/api/manager/contracts/" + contract2).session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number", is("D-002")))
                .andExpect(jsonPath("$.objectCount", is(0)));

        assertThat(contractRepository.count()).isEqualTo(2);
    }

    @Test
    void validationErrorsReturn400AndMissingReferences404() throws Exception {
        LoginSession manager = loginAs("manager", "manager-pass");

        // Empty lists
        mockMvc.perform(get("/api/manager/clients").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/manager/contracts").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/manager/objects").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        String longName201 = "а".repeat(201);
        String longPhone33 = "1".repeat(33);
        String longEmail121 = "a".repeat(116) + "@x.kz";

        // ----- Clients validation -----
        mockMvc.perform(postJson(manager, "/api/manager/clients", "{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Имя клиента обязательно")));

        mockMvc.perform(postJson(manager, "/api/manager/clients", "{\"name\":\"" + longName201 + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Имя клиента не длиннее 200 символов")));

        mockMvc.perform(postJson(manager, "/api/manager/clients",
                        "{\"name\":\"Клиент\",\"phone\":\"" + longPhone33 + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Телефон не длиннее 32 символов")));

        mockMvc.perform(postJson(manager, "/api/manager/clients",
                        "{\"name\":\"Клиент\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Некорректный email")));

        mockMvc.perform(postJson(manager, "/api/manager/clients",
                        "{\"name\":\"Клиент\",\"email\":\"" + longEmail121 + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", notNullValue()));

        mockMvc.perform(get("/api/manager/clients/99999").session(manager.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Клиент не найден: 99999")));

        mockMvc.perform(putJson(manager, "/api/manager/clients/99999", "{\"name\":\"Икс\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Клиент не найден: 99999")));

        long clientId = createClient(manager, "Клиент Б");

        // ----- Contracts validation -----
        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"number\":\"D-X\",\"currencyCode\":\"USD\",\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Клиент обязателен")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":99999,\"number\":\"D-X\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Клиент не найден: 99999")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"   \",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Номер договора обязателен")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"" + "N".repeat(65) + "\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Номер договора не длиннее 64 символов")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"   \","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Валюта договора обязательна")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"XXX\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Валюта не найдена: XXX")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"USD\","
                                + "\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Дата начала обязательна")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Дата окончания обязательна")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-02-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Дата окончания не может быть раньше даты начала")));

        mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-X\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-13-45\",\"endsOn\":\"2026-12-31\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", notNullValue()));

        mockMvc.perform(get("/api/manager/contracts/99999").session(manager.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Договор не найден: 99999")));

        mockMvc.perform(putJson(manager, "/api/manager/contracts/99999",
                        "{\"clientId\":" + clientId + ",\"number\":\"D-404\",\"currencyCode\":\"USD\","
                                + "\"startsOn\":\"2026-01-01\",\"endsOn\":\"2026-01-31\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Договор не найден: 99999")));

        long contractId = createContract(manager, clientId, "D-VAL", "USD", "2026-01-01", "2026-12-31");

        // ----- Objects validation -----
        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Договор обязателен")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":99999,\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":100}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Договор не найден: 99999")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"   \",\"address\":\"Адрес\",\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Название объекта обязательно")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"" + longName201 + "\",\"address\":\"Адрес\",\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Название объекта не длиннее 200 символов")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"   \",\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Адрес объекта обязателен")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"" + "A".repeat(301) + "\",\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Адрес не длиннее 300 символов")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Цена выхода должна быть больше нуля")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Цена выхода должна быть больше нуля")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":10.123}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Цена выхода: не более 2 знаков после запятой и 12 цифр целой части")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Цена выхода обязательна")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Цена выхода обязательна")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"areaSqm\":0,\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Площадь должна быть больше нуля")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"areaSqm\":-1,\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Площадь должна быть больше нуля")));

        mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"areaSqm\":1.234,\"exitPrice\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Площадь: не более 2 знаков после запятой и 8 цифр целой части")));

        mockMvc.perform(get("/api/manager/objects/99999").session(manager.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Объект не найден: 99999")));

        mockMvc.perform(putJson(manager, "/api/manager/objects/99999",
                        "{\"contractId\":" + contractId + ",\"name\":\"Объект\",\"address\":\"Адрес\",\"exitPrice\":100}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Объект не найден: 99999")));

        // Nothing was created by invalid requests
        mockMvc.perform(get("/api/manager/contracts").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/manager/objects").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        assertThat(cleaningObjectRepository.count()).isZero();
        assertThat(contractRepository.count()).isEqualTo(1);
    }

    @Test
    void catalogEndpointsAccessControl() throws Exception {
        List<String> paths = List.of(
                "/api/manager/clients",
                "/api/manager/contracts",
                "/api/manager/objects"
        );

        // Guest -> 401 JSON
        for (String path : paths) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        // Cleaner -> 403 JSON for GET and POST
        LoginSession cleaner = loginAs("cleaner", "cleaner-pass");
        for (String path : paths) {
            mockMvc.perform(get(path).session(cleaner.session()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.error", is("Доступ запрещён")));

            mockMvc.perform(postJson(cleaner, path, "{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.error", is("Доступ запрещён")));
        }

        // Manager POST without CSRF -> 403 JSON
        LoginSession manager = loginAs("manager", "manager-pass");
        mockMvc.perform(post("/api/manager/clients")
                        .session(manager.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Без CSRF\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", is("Доступ запрещён")));
        assertThat(clientRepository.count()).isZero();

        // Manager POST with CSRF -> 201
        mockMvc.perform(postJson(manager, "/api/manager/clients", "{\"name\":\"С CSRF\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("С CSRF")));
        assertThat(clientRepository.count()).isEqualTo(1);
    }

    @Test
    void flywayV3MigrationApplied() {
        for (String table : List.of("clients", "contracts", "cleaning_objects", "shifts", "shift_workers")) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE LOWER(table_name) = ?",
                    Integer.class, table);
            assertThat(count).as("table " + table + " must exist after V3").isEqualTo(1);
        }

        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '4' AND success = TRUE",
                Integer.class);
        assertThat(applied).as("Flyway migration V3 must be recorded as successful").isEqualTo(1);
    }

    @Test
    void teamWorkflow() throws Exception {
        var manager=loginAs("manager","manager-pass");
        var first=loginAs("cleaner","cleaner-pass");
        var second=userRepository.save(new User("second",passwordEncoder.encode("test-two"),"Два",Role.CLEANER,new BigDecimal("500"),true));
        userRepository.save(new User("other",passwordEncoder.encode("test-three"),"Три",Role.CLEANER,BigDecimal.ONE,true));
        var b=loginAs("second","test-two");
        var outsider=loginAs("other","test-three");
        var a=userRepository.findByLogin("cleaner").orElseThrow();
        var site=createObject(manager,createContract(manager,createClient(manager,"А"),"Т1","RUB","2026-01-01","2026-12-31"),"Дом","Улица","1800");
        var template="/api/manager/objects/"+site+"/tasks";
        mockMvc.perform(postJson(manager,template,"{}").param("name","Пол").param("mandatory","true")).andExpect(status().isOk());
        var plan="""
                {"objectId":%d,"startsAt":"2026-10-01T10:00","endsAt":"2026-10-01T11:00","workerIds":[%d,%d]}
                """;
        var base="/api/manager/shifts";
        mockMvc.perform(postJson(manager,base,plan.formatted(site,a.getId(),a.getId()))).andExpect(status().isBadRequest());
        jdbcTemplate.update("update users set hourly_rate=500 where role='CLEANER'");
        long id=idOf(mockMvc.perform(postJson(manager,base,plan.formatted(site,a.getId(),second.getId()))).andExpect(status().isOk()).andReturn());
        jdbcTemplate.update("update users set hourly_rate=900 where role='CLEANER'");
        jdbcTemplate.update("update cleaning_objects set exit_price=22");
        jdbcTemplate.update("delete from site_tasks");
        String mine="/api/cleaner/shifts", path=mine+"/"+id+"/", review=base+"/"+id+"/";
        for(var who:List.of(first,b)) mockMvc.perform(get(mine).session(who.session())).andExpect(jsonPath("$",hasSize(1)))
                .andExpect(jsonPath("$[0].workers").doesNotExist()).andExpect(jsonPath("$[0].tasks",hasSize(1)));
        mockMvc.perform(get(mine).session(outsider.session())).andExpect(jsonPath("$",hasSize(0)));
        mockMvc.perform(postJson(outsider,path+"start","{}")).andExpect(status().isNotFound());
        mockMvc.perform(postJson(first,review+"approve","{}")).andExpect(status().isForbidden());
        mockMvc.perform(postJson(first,path+"start","{}")).andExpect(status().isOk());
        mockMvc.perform(postJson(first,path+"start","{}")).andExpect(status().isBadRequest());
        mockMvc.perform(postJson(first,path+"submit","{}")).andExpect(status().isBadRequest());
        var task=jdbcTemplate.queryForObject("select id from shift_tasks",Long.class);
        mockMvc.perform(postJson(first,path+"task","{}").param("taskId",task.toString()).param("done","true")).andExpect(status().isOk());
        mockMvc.perform(postJson(first,path+"submit","{}")).andExpect(status().isBadRequest());
        mockMvc.perform(postJson(first,path+"stop","{}")).andExpect(status().isOk());
        mockMvc.perform(postJson(b,path+"start","{}")).andExpect(status().isOk());
        mockMvc.perform(postJson(b,path+"stop","{}")).andExpect(status().isOk());
        mockMvc.perform(postJson(first,path+"submit","{}")).andExpect(status().isOk());
        mockMvc.perform(postJson(manager,review+"return","{}").param("note","Повторить")).andExpect(status().isOk());
        mockMvc.perform(postJson(first,path+"submit","{}")).andExpect(status().isBadRequest());
        for(String action:List.of("start","stop","submit")) mockMvc.perform(postJson(first,path+action,"{}")).andExpect(status().isOk());
        for(int i=0;i<2;i++) mockMvc.perform(postJson(manager,review+"approve","{}")).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("select count(*) from shift_reviews",Long.class)).isEqualTo(2);
        jdbcTemplate.update("update work_logs set started_at=timestamp '2026-10-01 10:00:00',ended_at=case when shift_worker_id=(select min(id) from shift_workers) then timestamp '2026-10-01 10:30:00' else timestamp '2026-10-01 11:00:00' end");
        mockMvc.perform(postJson(manager,"/api/currencies/USD/rates","{\"rubPerUnit\":100}")).andExpect(status().isOk());
        mockMvc.perform(postJson(manager,"/api/manager/materials","{}").param("name","Мыло").param("price","1").param("unit","л").param("currency","USD")).andExpect(status().isOk());
        String material=jdbcTemplate.queryForObject("select id from materials",Long.class).toString();
        mockMvc.perform(postJson(manager,review+"usage","{}").param("materialId",material).param("qty","0").header("Idempotency-Key",java.util.UUID.randomUUID().toString())).andExpect(status().isBadRequest());
        mockMvc.perform(postJson(manager,review+"usage","{}").param("materialId",material).param("qty","2").header("Idempotency-Key",java.util.UUID.randomUUID().toString())).andExpect(status().isOk());
        mockMvc.perform(postJson(manager,"/api/currencies/USD/rates","{\"rubPerUnit\":200}")).andExpect(status().isOk());
        mockMvc.perform(get("/api/manager/report").session(manager.session())).andExpect(status().isOk())
            .andExpect(jsonPath("$.total.income").value(1800.0)).andExpect(jsonPath("$.total.cost").value(1200.0))
            .andExpect(jsonPath("$.total.profit").value(600.0)).andExpect(jsonPath("$.total.percent").value(50.0));
    }

    @Test
    void cleanerCannotReadPhotoFromUnassignedShift() throws Exception {
        var manager = loginAs("manager", "manager-pass");
        var assignedCleaner = loginAs("cleaner", "cleaner-pass");
        userRepository.save(new User("other", passwordEncoder.encode("test-other"),
                "Другой клинер", Role.CLEANER, BigDecimal.ONE, true));
        var otherCleaner = loginAs("other", "test-other");
        long cleanerId = userRepository.findByLogin("cleaner").orElseThrow().getId();
        long shiftId = createShiftForCleaner(manager, cleanerId);
        byte[] photo = {1, 2, 3};
        jdbcTemplate.update("insert into shift_photos(shift_id, author, mime, content) values (?, ?, ?, ?)",
                shiftId, cleanerId, "image/png", photo);
        long photoId = jdbcTemplate.queryForObject(
                "select id from shift_photos where shift_id = ?", Long.class, shiftId);

        mockMvc.perform(get("/api/photos/{id}", photoId).session(assignedCleaner.session()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(photo));
        mockMvc.perform(get("/api/photos/{id}", photoId).session(otherCleaner.session()))
                .andExpect(status().isNotFound());
    }

    @Test
    void profitabilityIsUndefinedWhenCostIsZero() throws Exception {
        var manager = loginAs("manager", "manager-pass");
        long cleanerId = userRepository.findByLogin("cleaner").orElseThrow().getId();
        long shiftId = createShiftForCleaner(manager, cleanerId);

        mockMvc.perform(get("/api/manager/report").session(manager.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows", hasSize(1)))
                .andExpect(jsonPath("$.rows[0].id").value(shiftId))
                .andExpect(jsonPath("$.rows[0].cost").value(0.0))
                .andExpect(jsonPath("$.rows[0].percent").value(nullValue()))
                .andExpect(jsonPath("$.total.cost").value(0.0))
                .andExpect(jsonPath("$.total.percent").value(nullValue()));
    }

    private long createShiftForCleaner(LoginSession manager, long cleanerId) throws Exception {
        long clientId = createClient(manager, "Клиент");
        long contractId = createContract(manager, clientId, "Т1", "RUB", "2026-01-01", "2026-12-31");
        long objectId = createObject(manager, contractId, "Дом", "Улица", "1800");
        String plan = """
                {"objectId":%d,"startsAt":"2026-10-01T10:00","endsAt":"2026-10-01T11:00","workerIds":[%d]}
                """.formatted(objectId, cleanerId);
        return idOf(mockMvc.perform(postJson(manager, "/api/manager/shifts", plan))
                .andExpect(status().isOk())
                .andReturn());
    }

    private long createClient(LoginSession manager, String name) throws Exception {
        MvcResult result = mockMvc.perform(postJson(manager, "/api/manager/clients",
                        "{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private long createContract(LoginSession manager, long clientId, String number,
                                String currency, String startsOn, String endsOn) throws Exception {
        MvcResult result = mockMvc.perform(postJson(manager, "/api/manager/contracts",
                        "{\"clientId\":" + clientId + ",\"number\":\"" + number + "\",\"currencyCode\":\"" + currency
                                + "\",\"startsOn\":\"" + startsOn + "\",\"endsOn\":\"" + endsOn + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private long createObject(LoginSession manager, long contractId, String name,
                              String address, String exitPrice) throws Exception {
        MvcResult result = mockMvc.perform(postJson(manager, "/api/manager/objects",
                        "{\"contractId\":" + contractId + ",\"name\":\"" + name + "\",\"address\":\"" + address
                                + "\",\"exitPrice\":" + exitPrice + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private long idOf(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private MockHttpServletRequestBuilder postJson(LoginSession session, String url, String body) throws Exception {
        Csrf csrf = fetchCsrfForSession(session.session());
        return post(url)
                .session(session.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .cookie(csrf.cookie)
                .header("X-XSRF-TOKEN", csrf.token);
    }

    private MockHttpServletRequestBuilder putJson(LoginSession session, String url, String body) throws Exception {
        Csrf csrf = fetchCsrfForSession(session.session());
        return put(url)
                .session(session.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .cookie(csrf.cookie)
                .header("X-XSRF-TOKEN", csrf.token);
    }

    private Csrf fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isNoContent())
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

    private LoginSession loginAs(String username, String password) throws Exception {
        Csrf csrf = fetchCsrf();
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", password)
                        .cookie(csrf.cookie)
                        .header("X-XSRF-TOKEN", csrf.token))
                .andReturn();
        assertThat(result.getResponse().getStatus()).as("login status for " + username).isEqualTo(204);
        org.springframework.mock.web.MockHttpSession session =
                (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return new LoginSession(session, csrf);
    }


    @Test
    void revokedSessionCannotAccessManagerApi() throws Exception {
        var manager=loginAs("manager","manager-pass");
        jdbcTemplate.update("update users set active=false where login='manager'");
        mockMvc.perform(get("/api/manager/report").session(manager.session()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reportClipsLaborAtPeriodBoundary() throws Exception {
        var manager=loginAs("manager","manager-pass");
        long cleaner=userRepository.findByLogin("cleaner").orElseThrow().getId();
        long shift=createShiftForCleaner(manager,cleaner);
        jdbcTemplate.update("update shifts set starts_at=timestamp '2026-09-30 23:00', ends_at=timestamp '2026-10-01 01:00', status='APPROVED' where id=?",shift);
        long assignment=jdbcTemplate.queryForObject("select id from shift_workers where shift_id=?",Long.class,shift);
        jdbcTemplate.update("insert into work_logs(shift_worker_id,started_at,ended_at,kind) values(?,timestamp '2026-09-30 23:00',timestamp '2026-10-01 01:00','PRIMARY')",assignment);
        mockMvc.perform(get("/api/manager/report").param("from","2026-10-01T00:00").param("to","2026-11-01T00:00").session(manager.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total.labor").value(1500.0))
                .andExpect(jsonPath("$.total.income").value(0.0));
        mockMvc.perform(get("/api/manager/report").param("from","2026-09-01T00:00").param("to","2026-10-01T00:00").session(manager.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total.labor").value(1500.0));
    }

    @Test
    void materialUsageRetryIsIdempotent() throws Exception {
        var manager=loginAs("manager","manager-pass");
        long cleaner=userRepository.findByLogin("cleaner").orElseThrow().getId();
        long shift=createShiftForCleaner(manager,cleaner);
        jdbcTemplate.update("insert into materials(name,unit,price,currency,rub) values('Soap','L',100,'RUB',100)");
        long material=jdbcTemplate.queryForObject("select id from materials where name='Soap'",Long.class);
        String key=java.util.UUID.randomUUID().toString();
        for(int i=0;i<2;i++) {
            mockMvc.perform(postJson(manager,"/api/manager/shifts/"+shift+"/usage","")
                    .param("materialId",String.valueOf(material)).param("qty","2").header("Idempotency-Key",key))
                    .andExpect(status().isOk());
        }
        assertThat(jdbcTemplate.queryForObject("select count(*) from material_usage where shift_id=?",Long.class,shift)).isEqualTo(1L);
        mockMvc.perform(postJson(manager,"/api/manager/shifts/"+shift+"/usage","")
                .param("materialId",String.valueOf(material)).param("qty","3").header("Idempotency-Key",key))
                .andExpect(status().isBadRequest());
    }

    private record Csrf(Cookie cookie, String token) {
    }

    private record LoginSession(org.springframework.mock.web.MockHttpSession session, Csrf csrf) {
    }
}
