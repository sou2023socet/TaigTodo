package com.example.todolist.persistence;

import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;
import com.example.todolist.model.Permission;
import com.example.todolist.model.Priority;
import com.example.todolist.model.Todo;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.WorkspaceRole;
import com.example.todolist.repository.AuthTokenConsumer;
import com.example.todolist.repository.AuthTokenRepository;
import com.example.todolist.repository.TodoRepository;
import com.example.todolist.repository.TodoSearchRepository;
import com.example.todolist.repository.TodoSectionNameRepository;
import com.example.todolist.repository.UserRepository;
import com.example.todolist.repository.WorkspaceRoleRepository;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.database.type=postgresql",
        "app.database.auto-create=false",
        "app.seed-sample-data=false",
        "app.project-access-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.secret=local-test-secret-that-is-long-enough",
        "spring.datasource.url=jdbc:h2:mem:taigtodo;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.hikari.maximum-pool-size=4",
        "spring.datasource.hikari.minimum-idle=1",
        "spring.datasource.hikari.idle-timeout=30000",
        "spring.datasource.hikari.max-lifetime=60000",
        "spring.datasource.hikari.keepalive-time=30000",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
class RelationalPersistenceTest {
    @Autowired
    private HikariDataSource dataSource;

    @Autowired
    private TodoRepository todoRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private AuthTokenConsumer authTokenConsumer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TodoSearchRepository todoSearchRepository;

    @Autowired
    private TodoSectionNameRepository todoSectionNameRepository;

    @Autowired
    private WorkspaceRoleRepository workspaceRoleRepository;

    @Test
    void hikariSettingsAreAppliedToTheRelationalDataSource() {
        assertThat(dataSource.getMaximumPoolSize()).isEqualTo(4);
        assertThat(dataSource.getMinimumIdle()).isEqualTo(1);
        assertThat(dataSource.getMaxLifetime()).isEqualTo(60_000);
        assertThat(dataSource.getKeepaliveTime()).isEqualTo(30_000);
    }

    @Test
    void generatedLoginChallengeIdCanBeLoadedAfterJpaSave() {
        AuthToken challenge = new AuthToken();
        challenge.setUsername("sql-user");
        challenge.setTenantId("tenant-sql");
        challenge.setType(AuthTokenType.LOGIN_CODE);
        challenge.setTokenHash("hashed-login-code");
        challenge.setCreatedAt(Instant.now());
        challenge.setExpiresAt(Instant.now().plusSeconds(600));

        AuthToken savedChallenge = authTokenRepository.save(challenge);

        assertThat(savedChallenge.getId()).isNotBlank();
        assertThat(authTokenRepository.findById(savedChallenge.getId())).isPresent();
    }

    @Test
    void relationalRepositoriesPersistAndSearchApplicationData() {
        UserAccount user = new UserAccount("sql-user", "hashed-password", "tenant-sql", "sql@example.test");
        user.setPermissions(Set.of(Permission.EDIT_TICKET));
        user.setDeniedPermissions(Set.of(Permission.DELETE_TICKET));
        user.setPhoneNumber(1234567890L);
        userRepository.save(user);

        WorkspaceRole role = new WorkspaceRole();
        role.setTenantId("tenant-sql");
        role.setName("Developer");
        role.setPermissions(Set.of(Permission.EDIT_TICKET));
        role.setStatusPermissions(Set.of("OPEN"));
        workspaceRoleRepository.save(role);

        Todo todo = new Todo();
        todo.setTenantId("tenant-sql");
        todo.setTopic("Relational persistence");
        todo.setSummaryPoints("Searchable note");
        todo.setStatus("OPEN");
        todo.setPriority(Priority.HIGH);
        todo.setSection("Engineering");
        todoRepository.save(todo);

        assertThat(userRepository.findByUsername("sql-user")).isPresent();
        assertThat(userRepository.findByUsername("sql-user").orElseThrow().getPermissions())
                .containsExactly(Permission.EDIT_TICKET);
        assertThat(workspaceRoleRepository.findByTenantIdAndName("tenant-sql", "Developer"))
                .get()
                .satisfies(savedRole -> assertThat(savedRole.getStatusPermissions()).containsExactly("OPEN"));
        Page<Todo> page = todoSearchRepository.search(
                "tenant-sql", null, "OPEN", Priority.HIGH, null, null,
                "persistence", PageRequest.of(0, 10), null);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(Todo::getTopic).containsExactly("Relational persistence");
        assertThat(todoSectionNameRepository.findDistinctSectionNames("tenant-sql"))
                .containsExactly("Engineering");

        AuthToken token = new AuthToken();
        token.setUsername("sql-user");
        token.setTenantId("tenant-sql");
        token.setType(AuthTokenType.LOGIN_CODE);
        token.setTokenHash("single-use-hash");
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(Instant.now().plusSeconds(600));
        authTokenRepository.save(token);

        assertThat(authTokenConsumer.consume(
                token.getId(), AuthTokenType.LOGIN_CODE, "single-use-hash", Instant.now()))
                .isPresent();
        assertThat(authTokenRepository.findById(token.getId())).isEmpty();
    }
}
