package com.example.todolist.persistence;

import com.example.todolist.repository.TodoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.database.type=mongodb",
        "app.seed-sample-data=false",
        "app.project-access-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.secret=local-test-secret-that-is-long-enough",
        "spring.data.mongodb.uri=mongodb://localhost:27017/taigtodo_test"
})
class MongoPersistenceContextTest {
    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private TodoRepository todoRepository;

    @Test
    void mongoProfileCreatesMongoPersistenceBeans() {
        assertThat(mongoTemplate).isNotNull();
        assertThat(todoRepository).isNotNull();
    }
}
