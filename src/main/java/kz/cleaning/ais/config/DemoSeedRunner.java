package kz.cleaning.ais.config;

import kz.cleaning.ais.user.Role;
import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
public class DemoSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final boolean demoSeedEnabled;
    private final boolean demoScenarioEnabled;
    private final String managerPassword;
    private final String cleanerPassword;

    public DemoSeedRunner(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JdbcTemplate jdbc,
                          @Value("${app.demo-seed:false}") boolean demoSeedEnabled,
                          @Value("${app.demo-scenario:false}") boolean demoScenarioEnabled,
                          @Value("${app.manager-password:}") String managerPassword,
                          @Value("${app.cleaner-password:}") String cleanerPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
        this.demoSeedEnabled = demoSeedEnabled;
        this.demoScenarioEnabled = demoScenarioEnabled;
        this.managerPassword = managerPassword;
        this.cleanerPassword = cleanerPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!demoSeedEnabled) {
            return;
        }

        if (demoScenarioEnabled) {
            jdbc.execute("lock table users, clients in share row exclusive mode");
            boolean hasData = Boolean.TRUE.equals(jdbc.queryForObject("""
                    select exists (select 1 from clients)
                        or exists (select 1 from users where login not in ('manager', 'cleaner'))
                    """, Boolean.class));
            if (hasData) {
                return;
            }
        }

        validatePassword("APP_MANAGER_PASSWORD", managerPassword);
        validatePassword("APP_CLEANER_PASSWORD", cleanerPassword);
        createIfMissing("manager", "Руководитель", Role.MANAGER, null, managerPassword);
        createIfMissing("cleaner", "Клинер", Role.CLEANER, new BigDecimal("1500.00"), cleanerPassword);

        if (demoScenarioEnabled) {
            userRepository.flush();
            var script = new ResourceDatabasePopulator(new ClassPathResource("demo.sql"));
            script.setSqlScriptEncoding("UTF-8");
            script.setSeparator(ScriptUtils.EOF_STATEMENT_SEPARATOR);
            script.execute(jdbc.getDataSource());
        }
    }

    private void validatePassword(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Демосид включён, но переменная " + name + " не задана. " +
                    "Укажите пароль в переменной окружения или отключите APP_DEMO_SEED.");
        }
    }

    private void createIfMissing(String login, String fullName, Role role, BigDecimal hourlyRate, String rawPassword) {
        if (userRepository.existsByLogin(login)) {
            log.info("Демопользователь '{}' уже существует, пропуск создания", login);
            return;
        }
        User user = new User(login, passwordEncoder.encode(rawPassword), fullName, role, hourlyRate, true);
        userRepository.save(user);
        log.info("Создан демопользователь '{}'", login);
    }
}
