/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package io.github.openfeign.querydsl.sql.json.types;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.querydsl.sql.types.AbstractType;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/** PostgreSQL needs untyped JSON parameters, and H2 parses only binary parameters as JSON */
@Deprecated
public class JsonNodeType extends AbstractType<JsonNode> {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  public static final JsonNodeType DEFAULT = new JsonNodeType(Types.VARCHAR);

  public static final JsonNodeType POSTGRESQL = new JsonNodeType(Types.OTHER);

  public static final JsonNodeType H2 = new JsonNodeType(Types.VARBINARY);

  private final ObjectMapper objectMapper;

  public JsonNodeType(int type) {
    this(type, OBJECT_MAPPER);
  }

  public JsonNodeType(int type, ObjectMapper objectMapper) {
    super(type);
    this.objectMapper = objectMapper;
  }

  @Override
  public Class<JsonNode> getReturnedClass() {
    return JsonNode.class;
  }

  @Override
  public JsonNode getValue(ResultSet rs, int startIndex) throws SQLException {
    var json = rs.getString(startIndex);
    if (json == null) {
      return null;
    }
    try {
      return objectMapper.readTree(json);
    } catch (JsonProcessingException e) {
      throw new SQLException("Invalid JSON in column " + startIndex, e);
    }
  }

  @Override
  public void setValue(PreparedStatement st, int startIndex, JsonNode value) throws SQLException {
    var json = toJson(value);
    switch (getSQLTypes()[0]) {
      case Types.OTHER -> st.setObject(startIndex, json, Types.OTHER);
      case Types.VARBINARY -> st.setBytes(startIndex, json.getBytes(StandardCharsets.UTF_8));
      default -> st.setString(startIndex, json);
    }
  }

  @Override
  public String getLiteral(JsonNode value) {
    var json = toJson(value);
    return switch (getSQLTypes()[0]) {
      case Types.OTHER -> "'" + json.replace("'", "''") + "'";
      case Types.VARBINARY -> "JSON '" + json.replace("'", "''") + "'";
      default -> json;
    };
  }

  private String toJson(JsonNode value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException(e);
    }
  }
}
