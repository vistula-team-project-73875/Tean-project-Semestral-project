package finance;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
@Profile("cloud")
class CloudDatabase {
    @Bean
    HikariDataSource dataSource(@Value("${DATABASE_URL}") String connection) {
        // Keep credentials out of the JDBC URL and diagnostics.
        URI uri;
        try {
            uri = URI.create(connection);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid PostgreSQL connection string");
        }
        if (!"postgresql".equals(uri.getScheme()) || uri.getHost() == null ||
            uri.getUserInfo() == null || !uri.getUserInfo().contains(":") ||
            !uri.getPath().matches("/[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException("Expected a PostgreSQL connection string with credentials");
        }
        String[] login = uri.getUserInfo().split(":", 2);
        String port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
        String ssl = "127.0.0.1".equals(uri.getHost()) ? "disable" : "verify-full";
        HikariDataSource pool = new HikariDataSource();
        pool.setJdbcUrl("jdbc:postgresql://" + uri.getHost() + port + uri.getPath() + "?sslmode=" + ssl);
        // Use the JRE CA bundle in the container, retaining certificate and hostname checks.
        if ("verify-full".equals(ssl)) {
            pool.addDataSourceProperty("sslfactory", "org.postgresql.ssl.DefaultJavaSSLFactory");
        }
        pool.setUsername(login[0]);
        pool.setPassword(login[1]);
        pool.setMaximumPoolSize(4);
        pool.setMinimumIdle(0);
        pool.setIdleTimeout(60000);
        return pool;
    }
}
