/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.sql.codegen;

import com.querydsl.codegen.EntityType;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Reads check constraints from the standard {@code information_schema} views, where the database
 * provides them, for {@link SchemaTableSerializer}.
 */
public class CheckConstraintReader implements TableMetadataReader {

  /** Entity data key of a {@code Map<String, String>} from constraint name to check clause */
  public static final String CHECKS = "CHECKS";

  private static final Logger logger = Logger.getLogger(CheckConstraintReader.class.getName());

  private static final List<String> PRODUCTS =
      List.of("postgresql", "mysql", "mariadb", "h2", "hsql", "sql server", "cockroach");

  private static final Pattern NOT_NULL = Pattern.compile("(?i)^\\(?[\\w.\"`]+ is not null\\)?$");

  @Override
  public void read(
      DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException {
    var product = md.getDatabaseProductName().toLowerCase(Locale.ROOT);
    var owner = schema != null ? schema : catalog;
    String sql;
    if (product.contains("oracle")) {
      sql =
          "select constraint_name, search_condition_vc from all_constraints"
              + " where constraint_type = 'C' and table_name = ?"
              + (owner != null ? " and owner = ?" : "")
              + " order by constraint_name";
    } else if (product.startsWith("db2")) {
      sql =
          "select constname, text from syscat.checks where type = 'C' and tabname = ?"
              + (owner != null ? " and tabschema = ?" : "")
              + " order by constname";
    } else if (PRODUCTS.stream().anyMatch(product::contains)) {
      sql =
          "select cc.constraint_name, cc.check_clause"
              + " from information_schema.table_constraints tc"
              + " join information_schema.check_constraints cc"
              + " on cc.constraint_name = tc.constraint_name"
              + " and cc.constraint_schema = tc.constraint_schema"
              + " where tc.constraint_type = 'CHECK' and tc.table_name = ?"
              + (owner != null ? " and tc.table_schema = ?" : "")
              + " order by cc.constraint_name";
    } else {
      return;
    }
    Map<String, String> checks = new LinkedHashMap<>();
    try (var statement = md.getConnection().prepareStatement(sql)) {
      statement.setString(1, table);
      if (owner != null) {
        statement.setString(2, owner);
      }
      try (var rows = statement.executeQuery()) {
        while (rows.next()) {
          var name = rows.getString(1);
          var clause = rows.getString(2);
          if (!name.endsWith("_not_null") && !NOT_NULL.matcher(clause.trim()).matches()) {
            checks.put(name, clause);
          }
        }
      }
    } catch (SQLException e) {
      logger.fine("No check constraints for " + table + ": " + e.getMessage());
    }
    entityType.getData().put(CHECKS, checks);
  }
}
