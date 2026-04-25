package com.ai_agent.project_builder.service;

import java.util.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SchemaGeneratorServiceSupaBase {

    private static final Logger log =
            LoggerFactory.getLogger(SchemaGeneratorServiceSupaBase.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 🔥 MAIN METHOD
    @Transactional
    public String createProjectSchema(Map<String, Object> data) {

        try {
            log.info("🚀 Starting project schema creation");

            String baseName = sanitize(data.get("projectName").toString());
            String schemaName = generateUniqueSchemaName(baseName);

            data.put("projectName", schemaName);

            String sql = generateSchemaSQL(data);

            executeSQL(sql);

            applyRLSAndPolicies(data);

            log.info("✅ Schema created successfully: {}", schemaName);

            return schemaName;

        } catch (Exception e) {
            log.error("❌ Failed to create schema", e);
            throw new RuntimeException("Project creation failed", e);
        }
    }

    // 🔥 Generate Unique Schema Name
    public String generateUniqueSchemaName(String baseName) {

        String schemaName = baseName;
        int counter = 0;

        while (schemaExists(schemaName)) {
            counter++;
            schemaName = baseName + "_" + counter;
        }

        return schemaName;
    }

    // 🔥 Check if schema exists
    public boolean schemaExists(String schemaName) {

        String sql = """
                SELECT COUNT(*)
                FROM information_schema.schemata
                WHERE schema_name = ?
                """;

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, schemaName);

        return count != null && count > 0;
    }

    // 🔥 Generate SQL
    public String generateSchemaSQL(Map<String, Object> data) {

        StringBuilder sql = new StringBuilder();

        String schemaName = sanitize(data.get("projectName").toString());

        sql.append("CREATE SCHEMA IF NOT EXISTS ")
           .append(schemaName)
           .append(";\n\n");

        List<Map<String, Object>> tables =
                (List<Map<String, Object>>) data.get("tables");

        for (Map<String, Object> table : tables) {

            String tableName = sanitize(table.get("name").toString());

            sql.append("CREATE TABLE IF NOT EXISTS ")
               .append(schemaName)
               .append(".")
               .append(tableName)
               .append(" (\n");

            List<Map<String, Object>> columns =
                    (List<Map<String, Object>>) table.get("columns");

            Set<String> columnNames = new HashSet<>();
            List<String> columnDefs = new ArrayList<>();

            for (Map<String, Object> col : columns) {

                String columnName = sanitize(col.get("name").toString());

                if (!columnNames.add(columnName.toLowerCase())) {
                    log.warn("Duplicate column skipped: {}", columnName);
                    continue;
                }

                String type = col.get("type").toString();

                String constraints = "";

                if (col.get("constraints") instanceof Map) {
                    Map<String, Object> constraintMap =
                            (Map<String, Object>) col.get("constraints");

                    constraints = buildConstraints(constraintMap, schemaName);
                }

                String columnDef = columnName + " " + type +
                        (constraints.isEmpty() ? "" : " " + constraints);

                columnDefs.add(columnDef);
            }

            // Add created_at automatically
            if (!columnNames.contains("created_at")) {
                columnDefs.add("created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP");
            }

            sql.append("  ")
               .append(String.join(",\n  ", columnDefs))
               .append("\n);\n\n");
        }

        return sql.toString();
    }
    
    

    // 🔥 Build SQL Constraints Properly
    private String buildConstraints(Map<String, Object> constraintMap,
                                    String schemaName) {

        StringBuilder sb = new StringBuilder();

        // PRIMARY KEY
        if (Boolean.TRUE.equals(constraintMap.get("primary_key"))) {
            sb.append("PRIMARY KEY ");
        }

        // UNIQUE
        if (Boolean.TRUE.equals(constraintMap.get("unique"))) {
            sb.append("UNIQUE ");
        }

        // NOT NULL
        if (Boolean.TRUE.equals(constraintMap.get("not_null"))
                || Boolean.TRUE.equals(constraintMap.get("not null"))) {
            sb.append("NOT NULL ");
        }

        // DEFAULT
        if (constraintMap.containsKey("default")) {

            Object defaultVal = constraintMap.get("default");

            if (defaultVal instanceof Map) {
                Map<String, Object> defaultMap =
                        (Map<String, Object>) defaultVal;

                if (defaultMap.containsKey("function")) {
                    sb.append("DEFAULT ")
                      .append(defaultMap.get("function"))
                      .append(" ");
                }

            } else {
                sb.append("DEFAULT ")
                  .append(defaultVal)
                  .append(" ");
            }
        }

        // FOREIGN KEY
        if (constraintMap.containsKey("references")) {

            String refTable = sanitize(
                    constraintMap.get("references").toString());

            sb.append("REFERENCES ")
              .append(schemaName)
              .append(".")
              .append(refTable)
              .append(" ");
        }

        return sb.toString().trim();
    }

    // 🔥 Execute SQL
    public void executeSQL(String sql) {

        String[] queries = sql.split(";");

        for (String query : queries) {

            if (!query.trim().isEmpty()) {

                jdbcTemplate.execute(query);
            }
        }
    }

    // 🔥 Apply Row Level Security
    private void applyRLSAndPolicies(Map<String, Object> data) {

        String schemaName = sanitize(data.get("projectName").toString());

        List<Map<String, Object>> tables =
                (List<Map<String, Object>>) data.get("tables");

        for (Map<String, Object> table : tables) {

            String tableName = sanitize(table.get("name").toString());

            try {

                String enableRLS =
                        "ALTER TABLE " + schemaName + "." + tableName +
                        " ENABLE ROW LEVEL SECURITY;";

                String policy =
                        "CREATE POLICY \"Allow all\" ON "
                        + schemaName + "." + tableName +
                        " FOR ALL USING (true);";

                jdbcTemplate.execute(enableRLS);
                jdbcTemplate.execute(policy);

            } catch (Exception e) {

                log.warn("RLS failed for {}.{}: {}",
                        schemaName, tableName, e.getMessage());
            }
        }
    }

    // 🔥 Sanitize identifiers
    private String sanitize(String input) {

        return input.replaceAll("[^a-zA-Z0-9_]", "")
                    .toLowerCase();
    }
}