package kz.cleaning.ais;

import kz.cleaning.ais.config.DemoSeedRunner;
import kz.cleaning.ais.user.Role;
import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.demo-seed=true",
        "app.manager-password=test-manager-pass",
        "app.cleaner-password=test-cleaner-pass",
        "spring.datasource.url=jdbc:h2:mem:cleaning_ais_seed;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
class DemoSeedRunnerTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DemoSeedRunner demoSeedRunner;

    @Test
    void seedsDemoUsersAndDoesNotCreateDuplicatesOrResetPasswords() throws Exception {
        List<User> usersAfterStartup = userRepository.findAll();
        assertThat(usersAfterStartup).hasSize(2);

        User manager = userRepository.findByLogin("manager").orElseThrow();
        User cleaner = userRepository.findByLogin("cleaner").orElseThrow();

        assertThat(manager.getFullName()).isEqualTo("Руководитель");
        assertThat(manager.getRole()).isEqualTo(Role.MANAGER);
        assertThat(manager.getHourlyRate()).isNull();
        assertThat(manager.isActive()).isTrue();
        assertThat(passwordEncoder.matches("test-manager-pass", manager.getPasswordHash())).isTrue();

        assertThat(cleaner.getFullName()).isEqualTo("Клинер");
        assertThat(cleaner.getRole()).isEqualTo(Role.CLEANER);
        assertThat(cleaner.getHourlyRate()).isEqualByComparingTo("1500.00");
        assertThat(cleaner.isActive()).isTrue();
        assertThat(passwordEncoder.matches("test-cleaner-pass", cleaner.getPasswordHash())).isTrue();

        String managerHashBefore = manager.getPasswordHash();
        String cleanerHashBefore = cleaner.getPasswordHash();

        // Run seed again (simulates repeated startup)
        demoSeedRunner.run(new DefaultApplicationArguments(new String[0]));
        demoSeedRunner.run(new DefaultApplicationArguments(new String[0]));

        assertThat(userRepository.count()).isEqualTo(2);
        User managerAfter = userRepository.findByLogin("manager").orElseThrow();
        User cleanerAfter = userRepository.findByLogin("cleaner").orElseThrow();
        assertThat(managerAfter.getPasswordHash()).isEqualTo(managerHashBefore);
        assertThat(cleanerAfter.getPasswordHash()).isEqualTo(cleanerHashBefore);
    }
}
