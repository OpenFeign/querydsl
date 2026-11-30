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
import com.querydsl.codegen.GeneratedAnnotationResolver;
import com.querydsl.codegen.Property;
import com.querydsl.codegen.QueryTypeFactory;
import com.querydsl.codegen.Serializer;
import com.querydsl.codegen.SerializerConfig;
import com.querydsl.codegen.TypeMappings;
import com.querydsl.codegen.utils.CodeWriter;
import com.querydsl.codegen.utils.model.ClassType;
import com.querydsl.codegen.utils.model.Parameter;
import com.querydsl.codegen.utils.model.SimpleType;
import com.querydsl.codegen.utils.model.Type;
import com.querydsl.codegen.utils.model.Types;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.codegen.support.ForeignKeyData;
import com.querydsl.sql.codegen.support.IndexData;
import com.querydsl.sql.codegen.support.PrimaryKeyData;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.sql.DatabaseMetaData;
import java.sql.JDBCType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * Serializes {@code querydsl-sql-schema} table declarations, selected by {@code
 * MetadataExporterConfig.isSchemaDsl()}.
 */
public class SchemaTableSerializer implements Serializer {

  public static final String TYPE_NAME = "TYPE_NAME";

  public static final String COLUMN_DEF = "COLUMN_DEF";

  public static final String IS_AUTOINCREMENT = "IS_AUTOINCREMENT";

  /** Property data key for a column size that JDBC metadata does not report */
  public static final String COLUMN_SIZE = "COLUMN_SIZE";

  private static final Logger logger = Logger.getLogger(SchemaTableSerializer.class.getName());

  private static final String SCHEMA_PACKAGE = "com.querydsl.sql.schema";

  private static final String DSL_PACKAGE = "com.querydsl.core.types.dsl";

  private record Column(String pathType, String call) {}

  private final TypeMappings typeMappings;

  private final NamingStrategy namingStrategy;

  private final QueryTypeFactory queryTypeFactory;

  private final SchemaTypeMappings schemaTypeMappings;

  private final Class<? extends Annotation> generatedAnnotationClass;

  @Inject
  public SchemaTableSerializer(
      TypeMappings typeMappings,
      NamingStrategy namingStrategy,
      QueryTypeFactory queryTypeFactory,
      SchemaTypeMappings schemaTypeMappings,
      @Named(SQLCodegenModule.GENERATED_ANNOTATION_CLASS)
          Class<? extends Annotation> generatedAnnotationClass) {
    this.typeMappings = typeMappings;
    this.namingStrategy = namingStrategy;
    this.queryTypeFactory = queryTypeFactory;
    this.schemaTypeMappings = schemaTypeMappings;
    this.generatedAnnotationClass = generatedAnnotationClass;
  }

  public SchemaTableSerializer(
      TypeMappings typeMappings,
      NamingStrategy namingStrategy,
      QueryTypeFactory queryTypeFactory,
      SchemaTypeMappings schemaTypeMappings) {
    this(
        typeMappings,
        namingStrategy,
        queryTypeFactory,
        schemaTypeMappings,
        GeneratedAnnotationResolver.resolveDefault());
  }

  @Override
  public void serialize(EntityType model, SerializerConfig serializerConfig, CodeWriter writer)
      throws IOException {
    var queryType = typeMappings.getPathType(model, model, true);
    var beans = !queryType.getFullName().equals(model.getFullName());
    var packageName = queryType.getPackageName();
    Set<String> imports = new TreeSet<>();
    imports.add(SCHEMA_PACKAGE + ".Table");
    imports.add(PathMetadata.class.getName());
    imports.add(generatedAnnotationClass.getName());
    Type rowType = beans ? model : new ClassType(Tuple.class);
    importType(rowType, packageName, imports);

    List<Property> properties = new ArrayList<>(model.getProperties());
    properties.removeIf(property -> column(property) == null);
    properties.sort(Comparator.comparingInt(property -> column(property).getIndex()));
    Map<String, String> fieldsByColumn = new HashMap<>();
    List<String> declarations = new ArrayList<>();
    for (Property property : properties) {
      var column = column(property);
      fieldsByColumn.put(column.getName(), property.getEscapedName());
      var declared = declare(property, column, packageName, imports);
      declarations.add(
          "public final "
              + declared.pathType()
              + " "
              + property.getEscapedName()
              + " = "
              + declared.call()
              + ";");
    }

    var primaryKey = primaryKey(model);
    var rowName = simpleName(rowType, packageName, imports);
    if (primaryKey != null) {
      imports.add("com.querydsl.sql.PrimaryKey");
      declarations.add(
          "public final PrimaryKey<"
              + rowName
              + "> "
              + namingStrategy.getPropertyNameForPrimaryKey(primaryKey.getName(), model)
              + " = primaryKey("
              + literal("PRIMARY".equals(primaryKey.getName()) ? null : primaryKey.getName())
              + ", "
              + fields(primaryKey.getColumns(), fieldsByColumn)
              + ");");
    }
    for (ForeignKeyData foreignKey : foreignKeys(model)) {
      declarations.add(foreignKey(model, foreignKey, beans, packageName, fieldsByColumn, imports));
    }
    var indexes = new ArrayList<>(indexes(model, primaryKey, fieldsByColumn));
    @SuppressWarnings("unchecked")
    var checks = (Map<String, String>) model.getData().get(CheckConstraintReader.CHECKS);
    if (checks != null) {
      checks.forEach(
          (name, clause) ->
              indexes.add("checkSql(" + literal(name) + ", " + literal(clause) + ");"));
    }

    writer.packageDecl(packageName);
    writer.importClasses(imports.toArray(new String[0]));
    writer.javadoc(
        queryType.getSimpleName()
            + " is a Querydsl table declaration for "
            + model.getData().get("table"));
    writer.line(
        "@",
        generatedAnnotationClass.getSimpleName(),
        "(\"",
        SchemaTableSerializer.class.getName(),
        "\")");
    writer.beginClass(
        queryType, new SimpleType(SCHEMA_PACKAGE + ".Table", SCHEMA_PACKAGE, "Table", rowType));
    writer.privateStaticFinal(
        Types.LONG_P, "serialVersionUID", model.getFullName().hashCode() + "L");
    writer.publicStaticFinal(
        queryType,
        namingStrategy.getDefaultVariableName(model),
        "new " + queryType.getSimpleName() + "(\"" + namingStrategy.getDefaultAlias(model) + "\")");
    for (String declaration : declarations) {
      writer.line(declaration);
      writer.nl();
    }

    var schema = (String) model.getData().get("schema");
    var table = (String) model.getData().get("table");
    var rowClass = rowName + ".class";
    writer.beginConstructor(new Parameter("variable", Types.STRING));
    writer.line("this(variable, ", literal(schema), ", ", literal(table), ");");
    writer.end();

    writer.beginConstructor(
        new Parameter("variable", Types.STRING),
        new Parameter("schema", Types.STRING),
        new Parameter("table", Types.STRING));
    writer.line("super(", rowClass, ", variable, schema, table);");
    for (String index : indexes) {
      writer.line(index);
    }
    writer.end();

    writer.beginConstructor(new Parameter("metadata", new ClassType(PathMetadata.class)));
    writer.line("super(", rowClass, ", metadata, ", literal(schema), ", ", literal(table), ");");
    for (String index : indexes) {
      writer.line(index);
    }
    writer.end();

    writer.end();
  }

  private static ColumnMetadata column(Property property) {
    return (ColumnMetadata) property.getData().get("COLUMN");
  }

  private Column declare(
      Property property, ColumnMetadata column, String packageName, Set<String> imports) {
    var typeName = (String) property.getData().get(TYPE_NAME);
    var rawDefault = (String) property.getData().get(COLUMN_DEF);
    var columnDef = rawDefault != null ? rawDefault.trim() : null;
    var identity = Boolean.TRUE.equals(property.getData().get(IS_AUTOINCREMENT));
    var sizeOverride = (Integer) property.getData().get(COLUMN_SIZE);
    var size = sizeOverride != null ? sizeOverride : column.hasSize() ? column.getSize() : 0;
    var digits = column.hasDigits() ? column.getDigits() : 0;
    var name = literal(column.getName());

    List<String> spec = new ArrayList<>();
    if (identity) {
      spec.add("identity()");
    } else if (!column.isNullable()) {
      spec.add("notNull()");
    }
    if (!property.getName().equals(column.getName())) {
      spec.add("propertyName(" + literal(property.getName()) + ")");
    }

    var mapping = typeName != null ? schemaTypeMappings.get(typeName) : null;
    Column declared;
    if (mapping != null) {
      imports.add(mapping.columnTypesClass());
      importType(mapping.pathType(), packageName, imports);
      declared =
          new Column(
              simpleName(mapping.pathType(), packageName, imports),
              "column("
                  + name
                  + ", "
                  + mapping.expression().replace("{size}", String.valueOf(size)));
    } else {
      declared = standard(column, typeName, name, size, digits, imports);
    }
    if (!identity && columnDef != null && !columnDef.equalsIgnoreCase("null")) {
      var text = declared.pathType().equals("StringPath");
      if (text && !columnDef.startsWith("'") && !columnDef.contains("(")) {
        spec.add("defaultValue(" + literal(columnDef) + ")");
      } else {
        spec.add("defaultSql(" + literal(columnDef) + ")");
      }
    }
    var call = declared.call();
    if (!spec.isEmpty()) {
      call += ", c -> c." + String.join(".", spec);
    }
    return new Column(declared.pathType(), call + ")");
  }

  private static Column standard(
      ColumnMetadata column,
      @Nullable String typeName,
      String name,
      int size,
      int digits,
      Set<String> imports) {
    var type = typeName != null ? typeName.toLowerCase(Locale.ROOT) : "";
    if (type.equals("uuid")) {
      imports.add(DSL_PACKAGE + ".ComparablePath");
      imports.add("java.util.UUID");
      return new Column("ComparablePath<UUID>", "uuid(" + name);
    }
    if (type.equals("timestamptz") || type.equals("timestamp with time zone")) {
      return dateTime("OffsetDateTime", "timestampWithTimeZone(" + name, imports);
    }
    if (type.endsWith("text") || type.equals("clob")) {
      return string("text(" + name, imports);
    }
    if (type.equals("number") && digits == 0 && size > 0 && size <= 19) {
      if (size <= 5) {
        return number("Short", "smallint(" + name, imports);
      }
      return size <= 10
          ? number("Integer", "integer(" + name, imports)
          : number("Long", "bigint(" + name, imports);
    }
    switch (jdbcType(column)) {
      case TINYINT, SMALLINT:
        return number("Short", "smallint(" + name, imports);
      case INTEGER:
        return number("Integer", "integer(" + name, imports);
      case BIGINT:
        return number("Long", "bigint(" + name, imports);
      case DECIMAL, NUMERIC:
        if (size > 0 && size <= 1000) {
          imports.add("java.math.BigDecimal");
          return number("BigDecimal", "decimal(" + name + ", " + size + ", " + digits, imports);
        }
        break;
      case REAL:
        return number("Float", "real(" + name, imports);
      case FLOAT, DOUBLE:
        return number("Double", "doublePrecision(" + name, imports);
      case BIT, BOOLEAN:
        imports.add(DSL_PACKAGE + ".BooleanPath");
        return new Column("BooleanPath", "bool(" + name);
      case CHAR, NCHAR:
        return string("character(" + name + ", " + Math.max(size, 1), imports);
      case VARCHAR, NVARCHAR:
        if (size > 0 && size <= 65535) {
          return string("varchar(" + name + ", " + size, imports);
        }
        return string("text(" + name, imports);
      case LONGVARCHAR, LONGNVARCHAR, CLOB, NCLOB:
        return string("text(" + name, imports);
      case DATE:
        imports.add(DSL_PACKAGE + ".DatePath");
        imports.add("java.time.LocalDate");
        return new Column("DatePath<LocalDate>", "date(" + name);
      case TIME, TIME_WITH_TIMEZONE:
        imports.add(DSL_PACKAGE + ".TimePath");
        imports.add("java.time.LocalTime");
        return new Column("TimePath<LocalTime>", "time(" + name);
      case TIMESTAMP:
        return dateTime("LocalDateTime", "timestamp(" + name, imports);
      case TIMESTAMP_WITH_TIMEZONE:
        return dateTime("OffsetDateTime", "timestampWithTimeZone(" + name, imports);
      case BINARY, VARBINARY, LONGVARBINARY, BLOB:
        imports.add(DSL_PACKAGE + ".SimplePath");
        return new Column("SimplePath<byte[]>", "bytes(" + name);
      default:
        break;
    }
    imports.add(DSL_PACKAGE + ".SimplePath");
    imports.add(SCHEMA_PACKAGE + ".ColumnTypes");
    return new Column(
        "SimplePath<Object>",
        "column("
            + name
            + ", ColumnTypes.vendor("
            + literal(typeName != null ? typeName : "unknown")
            + ", Object.class)");
  }

  private static JDBCType jdbcType(ColumnMetadata column) {
    try {
      return JDBCType.valueOf(column.getJdbcType());
    } catch (IllegalArgumentException e) {
      return JDBCType.OTHER;
    }
  }

  private static Column number(String javaType, String call, Set<String> imports) {
    imports.add(DSL_PACKAGE + ".NumberPath");
    return new Column("NumberPath<" + javaType + ">", call);
  }

  private static Column string(String call, Set<String> imports) {
    imports.add(DSL_PACKAGE + ".StringPath");
    return new Column("StringPath", call);
  }

  private static Column dateTime(String javaType, String call, Set<String> imports) {
    imports.add(DSL_PACKAGE + ".DateTimePath");
    imports.add("java.time." + javaType);
    return new Column("DateTimePath<" + javaType + ">", call);
  }

  @Nullable
  private static PrimaryKeyData primaryKey(EntityType model) {
    @SuppressWarnings("unchecked")
    var keys = (Collection<PrimaryKeyData>) model.getData().get(PrimaryKeyData.class);
    return keys == null || keys.isEmpty() ? null : keys.iterator().next();
  }

  @SuppressWarnings("unchecked")
  private static Collection<ForeignKeyData> foreignKeys(EntityType model) {
    var keys = (Collection<ForeignKeyData>) model.getData().get(ForeignKeyData.class);
    return keys != null ? keys : List.of();
  }

  private String foreignKey(
      EntityType model,
      ForeignKeyData foreignKey,
      boolean beans,
      String packageName,
      Map<String, String> fieldsByColumn,
      Set<String> imports) {
    imports.add("com.querydsl.sql.ForeignKey");
    var targetRow = beans ? foreignKey.getType() : new ClassType(Tuple.class);
    var target = beans ? queryTypeFactory.create(foreignKey.getType()) : foreignKey.getType();
    importType(targetRow, packageName, imports);
    importType(target, packageName, imports);
    List<String> targetProperties = new ArrayList<>();
    for (String parentColumn : foreignKey.getParentColumns()) {
      targetProperties.add(literal(namingStrategy.getPropertyName(parentColumn, model)));
    }
    var actions = new StringBuilder();
    appendAction(actions, "onDelete", foreignKey.getDeleteRule(), imports);
    appendAction(actions, "onUpdate", foreignKey.getUpdateRule(), imports);

    String locals;
    String properties;
    if (foreignKey.getForeignColumns().size() == 1) {
      locals = fields(foreignKey.getForeignColumns(), fieldsByColumn);
      properties = targetProperties.get(0);
    } else {
      imports.add("java.util.List");
      locals = "List.of(" + fields(foreignKey.getForeignColumns(), fieldsByColumn) + ")";
      properties = "List.of(" + String.join(", ", targetProperties) + ")";
    }
    var spec = actions.isEmpty() ? "" : ", fk -> fk" + actions;
    if (spec.isEmpty() && foreignKey.getForeignColumns().size() > 1) {
      spec = ", fk -> {}";
    }
    return "public final ForeignKey<"
        + simpleName(targetRow, packageName, imports)
        + "> "
        + namingStrategy.getPropertyNameForForeignKey(foreignKey.getName(), model)
        + " = foreignKey("
        + literal(foreignKey.getName())
        + ", "
        + locals
        + ", "
        + simpleName(target, packageName, imports)
        + ".class, "
        + properties
        + spec
        + ");";
  }

  private static void appendAction(
      StringBuilder actions, String method, int rule, Set<String> imports) {
    var action =
        switch (rule) {
          case DatabaseMetaData.importedKeyCascade -> "CASCADE";
          case DatabaseMetaData.importedKeySetNull -> "SET_NULL";
          case DatabaseMetaData.importedKeySetDefault -> "SET_DEFAULT";
          case DatabaseMetaData.importedKeyRestrict -> "RESTRICT";
          default -> null;
        };
    if (action != null) {
      imports.add(SCHEMA_PACKAGE + ".ForeignKeyAction");
      actions.append('.').append(method).append("(ForeignKeyAction.").append(action).append(')');
    }
  }

  private List<String> indexes(
      EntityType model, @Nullable PrimaryKeyData primaryKey, Map<String, String> fieldsByColumn) {
    @SuppressWarnings("unchecked")
    var indexes = (Collection<IndexData>) model.getData().get(IndexData.class);
    if (indexes == null) {
      return List.of();
    }
    List<String> calls = new ArrayList<>();
    for (IndexData index : indexes) {
      var columns = Arrays.stream(index.getColumns()).map(this::normalize).toList();
      if (primaryKey != null
          && (index.getName().equalsIgnoreCase(primaryKey.getName())
              || index.getName().equals("PRIMARY")
              || (index.isUnique() && columns.equals(primaryKey.getColumns())))) {
        continue;
      }
      if (!index.isUnique()
          && foreignKeys(model).stream()
              .anyMatch(
                  foreignKey ->
                      index
                              .getName()
                              .toLowerCase(Locale.ROOT)
                              .startsWith(foreignKey.getName().toLowerCase(Locale.ROOT))
                          && columns.equals(foreignKey.getForeignColumns()))) {
        continue;
      }
      if (!fieldsByColumn.keySet().containsAll(columns)) {
        logger.warning("Skipping index " + index.getName() + " on expressions or unknown columns");
        continue;
      }
      calls.add(
          (index.isUnique() ? "uniqueIndex(" : "index(")
              + literal(index.getName())
              + ", "
              + fields(columns, fieldsByColumn)
              + ");");
    }
    return calls;
  }

  private String normalize(String column) {
    return namingStrategy.normalizeColumnName(column);
  }

  private static String fields(List<String> columns, Map<String, String> fieldsByColumn) {
    return columns.stream().map(fieldsByColumn::get).collect(Collectors.joining(", "));
  }

  private static void importType(Type type, String packageName, Set<String> imports) {
    if (!type.getPackageName().equals(packageName)
        && !type.getPackageName().equals("java.lang")
        && !type.getPackageName().isEmpty()) {
      imports.add(type.getFullName());
    }
    for (Type parameter : type.getParameters()) {
      importType(parameter, packageName, imports);
    }
  }

  private static String simpleName(Type type, String packageName, Set<String> imports) {
    return type.getGenericName(true, Set.of(packageName, "java.lang"), imports);
  }

  private static String literal(@Nullable String value) {
    if (value == null) {
      return "null";
    }
    return "\""
        + value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        + "\"";
  }
}
