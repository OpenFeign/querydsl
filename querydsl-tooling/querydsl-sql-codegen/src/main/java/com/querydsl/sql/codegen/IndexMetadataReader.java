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
import com.querydsl.sql.codegen.support.IndexData;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Reads the indexes of a table into {@code IndexData} for {@link SchemaTableSerializer}. */
public class IndexMetadataReader implements TableMetadataReader {

  private static final Pattern DERBY_SYSTEM_NAME = Pattern.compile("SQL\\d+-[0-9a-f-]+");

  @Override
  public void read(
      DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException {
    Map<String, List<String>> columns = new LinkedHashMap<>();
    Map<String, Boolean> unique = new LinkedHashMap<>();
    try (var indexes = md.getIndexInfo(catalog, schema, table, false, false)) {
      while (indexes.next()) {
        var name = indexes.getString("INDEX_NAME");
        var nonUnique = indexes.getBoolean("NON_UNIQUE");
        var type = indexes.getShort("TYPE");
        var column = indexes.getString("COLUMN_NAME");
        if (name == null
            || column == null
            || type == DatabaseMetaData.tableIndexStatistic
            || DERBY_SYSTEM_NAME.matcher(name).matches()) {
          continue;
        }
        columns.computeIfAbsent(name, key -> new ArrayList<>()).add(column);
        unique.put(name, !nonUnique);
      }
    }
    List<IndexData> data = new ArrayList<>(columns.size());
    for (var entry : columns.entrySet()) {
      var name = entry.getKey();
      if (name.startsWith("sqlite_autoindex_")) {
        name = table + "_" + String.join("_", entry.getValue()) + "_key";
      }
      var index = new IndexData(name, entry.getValue().toArray(new String[0]));
      index.setUnique(unique.get(entry.getKey()));
      data.add(index);
    }
    entityType.getData().put(IndexData.class, data);
  }
}
