package com.dataservice.test;

import com.dataservice.DataServiceSpringController;
import com.dataservice.domain.Data;
import com.dataservice.repository.DataRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertTrue;

// The other tests let Hibernate build the schema, which hid a missing migration. This one runs as deployed.
@SpringBootTest(classes = DataServiceSpringController.class)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.datasource.url=jdbc:h2:mem:migration;MODE=MySQL"
})
public class SchemaMigrationTest {

    @Autowired
    DataRepository repository;

    @Test
    public void migratedSchemaPassesValidationAndStoresData() {
        Data saved = repository.save(new Data(0, "migrated", "row"));
        assertTrue(repository.findById(saved.getId()).isPresent());
    }
}
