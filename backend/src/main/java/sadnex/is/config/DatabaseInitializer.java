package sadnex.is.config;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

@Component
public class DatabaseInitializer {
    private final DataSource dataSource;
    private final List<Resource> scripts;
    
    public DatabaseInitializer(DataSource dataSource,
                               EntityManagerFactory entityManagerFactory,
                               @Value("classpath:db/functions.sql") Resource functions,
                               @Value("classpath:db/admin.sql") Resource admin) {
        this.dataSource = dataSource;
        this.scripts = List.of(functions, admin);
    }

    @PostConstruct
    public void runScripts() throws SQLException, IOException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (Resource script : scripts) {
                statement.execute(script.getContentAsString(StandardCharsets.UTF_8));
            }
        }
    }
}
