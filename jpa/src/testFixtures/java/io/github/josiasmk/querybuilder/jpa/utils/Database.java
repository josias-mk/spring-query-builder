package io.github.josiasmk.querybuilder.jpa.utils;

import com.example.northwind.order.Order;
import jakarta.persistence.EntityManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

public final class Database {

    public static final boolean MYSQL = "mysql".equals(System.getProperty("db"));

    private static final JdbcDatabaseContainer<?> POSTGRES =
            MYSQL ? new MySQLContainer("mysql:8.4") : new PostgreSQLContainer("postgres:17-alpine");
    private static final List<String> SQL = new CopyOnWriteArrayList<>();
    private static final SessionFactory FACTORY;

    static {
        POSTGRES.start();
        Runtime.getRuntime().addShutdownHook(new Thread(POSTGRES::stop));
        FACTORY = configuration("create").setProperty("hibernate.default_batch_fetch_size", "50").buildSessionFactory();
        load();
    }

    private static Configuration configuration(String schema) {
        StatementInspector inspector = sql -> {
            SQL.add(sql);
            return sql;
        };
        Configuration configuration = new Configuration();
        for (Class<?> entity : Entities.ALL) {
            configuration.addAnnotatedClass(entity);
        }
        configuration
                .setProperty("jakarta.persistence.jdbc.url", POSTGRES.getJdbcUrl())
                .setProperty("jakarta.persistence.jdbc.user", POSTGRES.getUsername())
                .setProperty("jakarta.persistence.jdbc.password", POSTGRES.getPassword())
                .setProperty("hibernate.hbm2ddl.auto", schema)
                .setProperty("hibernate.generate_statistics", "true")
                .setProperty("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        configuration.getProperties().put("hibernate.session_factory.statement_inspector", inspector);
        return configuration;
    }

    public static SessionFactory factoryWithoutBatchSetting() {
        return configuration("none").buildSessionFactory();
    }

    private Database() {}

    private static void load() {
        try (Session session = FACTORY.openSession()) {
            Transaction transaction = session.beginTransaction();
            session.doWork(connection -> {
                try (Statement statement = connection.createStatement()) {
                    for (String line : lines("data.sql")) {
                        if (!line.isBlank()) {
                            statement.execute(line);
                        }
                    }
                }
            });
            for (int id : List.of(1, 2, 3, 5, 7, 8, 10, 11)) {
                session.createMutationQuery("update " + Order.class.getName() + " o set o.trackingId = :tracking where o.id = :id")
                        .setParameter("tracking", UUID.fromString(String.format("a0000000-0000-0000-0000-0000000000%02d", id)))
                        .setParameter("id", id)
                        .executeUpdate();
            }
            transaction.commit();
        }
    }

    private static List<String> lines(String resource) {
        try (InputStream stream = Database.class.getResourceAsStream("/db/" + resource)) {
            if (stream == null) {
                throw new IllegalStateException("missing test resource: " + resource);
            }
            return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static EntityManager entityManager() {
        return FACTORY.createEntityManager();
    }

    public static SessionFactory factory() {
        return FACTORY;
    }

    public static Map<String, String> jdbcProperties() {
        return Map.of(
                "jakarta.persistence.jdbc.url", POSTGRES.getJdbcUrl(),
                "jakarta.persistence.jdbc.user", POSTGRES.getUsername(),
                "jakarta.persistence.jdbc.password", POSTGRES.getPassword());
    }

    public static Connection connection() {
        try {
            String url = MYSQL ? POSTGRES.getJdbcUrl() + (POSTGRES.getJdbcUrl().contains("?") ? "&" : "?") + "allowMultiQueries=true"
                    : POSTGRES.getJdbcUrl();
            return DriverManager.getConnection(url, POSTGRES.getUsername(), POSTGRES.getPassword());
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void clearMeasures() {
        FACTORY.getStatistics().clear();
        SQL.clear();
    }

    public static long statements() {
        return FACTORY.getStatistics().getPrepareStatementCount();
    }

    public static List<String> sql() {
        return List.copyOf(SQL);
    }
}
