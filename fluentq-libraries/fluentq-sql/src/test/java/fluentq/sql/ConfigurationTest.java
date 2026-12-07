/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fluentq.core.alias.Gender;
import fluentq.sql.domain.QDateTest;
import fluentq.sql.domain.QSurvey;
import fluentq.sql.namemapping.ChainedNameMapping;
import fluentq.sql.namemapping.ChangeLetterCaseNameMapping;
import fluentq.sql.namemapping.ChangeLetterCaseNameMapping.LetterCase;
import fluentq.sql.namemapping.NameMapping;
import fluentq.sql.namemapping.PreConfiguredNameMapping;
import fluentq.sql.types.EnumByNameType;
import fluentq.sql.types.InputStreamType;
import fluentq.sql.types.Null;
import fluentq.sql.types.StringType;
import fluentq.sql.types.UtilDateType;
import fluentq.sql.types.XMLAsStringType;
import java.io.InputStream;
import java.math.BigInteger;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Locale;
import org.easymock.EasyMock;
import org.junit.jupiter.api.Test;

public class ConfigurationTest {

  @Test
  public void various() {
    var configuration = new Configuration(new H2Templates());
    //        configuration.setJavaType(Types.DATE, java.util.Date.class);
    configuration.register(new UtilDateType());
    configuration.register("person", "secureId", new EncryptedString());
    configuration.register("person", "gender", new EnumByNameType<>(Gender.class));
    configuration.register(new StringType());
    assertThat(configuration.getJavaType(java.sql.Types.VARCHAR, null, 0, 0, "person", "gender"))
        .isEqualTo(Gender.class);
  }

  @Test
  public void custom_type() {
    var configuration = new Configuration(new H2Templates());
    //        configuration.setJavaType(Types.BLOB, InputStream.class);
    configuration.register(new InputStreamType());
    assertThat(configuration.getJavaType(Types.BLOB, null, 0, 0, "", ""))
        .isEqualTo(InputStream.class);
  }

  @Test
  public void set_null() throws SQLException {
    var configuration = new Configuration(new H2Templates());
    //        configuration.register(new UntypedNullType());
    configuration.register("SURVEY", "NAME", new EncryptedString());
    var stmt = EasyMock.<PreparedStatement>createNiceMock(PreparedStatement.class);
    configuration.set(stmt, QSurvey.survey.name, 0, Null.DEFAULT);
  }

  @Test
  public void set_null_uses_path_type_when_templates_require_typed_nulls() throws SQLException {
    for (SQLTemplates templates :
        new SQLTemplates[] {DerbyTemplates.DEFAULT, SQLServer2012Templates.DEFAULT}) {
      var stmt = EasyMock.<PreparedStatement>createMock(PreparedStatement.class);
      stmt.setNull(1, Types.DATE);
      EasyMock.replay(stmt);
      new Configuration(templates).set(stmt, QDateTest.qDateTest.dateTest, 1, null);
      EasyMock.verify(stmt);
    }
  }

  @Test
  public void set_null_stays_untyped_when_templates_do_not_require_typed_nulls()
      throws SQLException {
    for (SQLTemplates templates :
        new SQLTemplates[] {H2Templates.DEFAULT, PostgreSQLTemplates.DEFAULT}) {
      var stmt = EasyMock.<PreparedStatement>createMock(PreparedStatement.class);
      stmt.setNull(1, Types.NULL);
      EasyMock.replay(stmt);
      new Configuration(templates).set(stmt, QDateTest.qDateTest.dateTest, 1, null);
      EasyMock.verify(stmt);
    }
  }

  @Test
  public void set_null_prefers_jdbc_type_of_column_metadata() throws SQLException {
    var stmt = EasyMock.<PreparedStatement>createMock(PreparedStatement.class);
    stmt.setNull(1, Types.VARCHAR);
    EasyMock.replay(stmt);
    new Configuration(DerbyTemplates.DEFAULT).set(stmt, QSurvey.survey.name, 1, Null.DEFAULT);
    EasyMock.verify(stmt);
  }

  @Test
  public void get_schema() {
    var configuration = new Configuration(new H2Templates());
    configuration.registerSchemaOverride("public", "pub");
    configuration.registerTableOverride("employee", "emp");
    configuration.registerTableOverride("public", "employee", "employees");

    assertThat(configuration.getOverride(new SchemaAndTable("public", "")).getSchema())
        .isEqualTo("pub");
    assertThat(configuration.getOverride(new SchemaAndTable("", "employee")).getTable())
        .isEqualTo("emp");
    assertThat(configuration.getOverride(new SchemaAndTable("public", "employee")).getTable())
        .isEqualTo("employees");

    configuration.setDynamicNameMapping(new PreConfiguredNameMapping());
    var notOverriddenSchemaAndTable = new SchemaAndTable("notoverridden", "notoverridden");
    assertThat(configuration.getOverride(notOverriddenSchemaAndTable))
        .isEqualTo(notOverriddenSchemaAndTable);

    configuration.setDynamicNameMapping(
        new ChangeLetterCaseNameMapping(LetterCase.UPPER, Locale.ENGLISH));
    var notDirectOverriden = "notDirectOverriden";
    assertThat(
            configuration.getOverride(new SchemaAndTable("public", notDirectOverriden)).getTable())
        .isEqualTo(notDirectOverriden.toUpperCase(Locale.ENGLISH));
  }

  @Test
  public void columnOverride() {
    var configuration = new Configuration(new H2Templates());
    assertThat(
            configuration.getColumnOverride(
                new SchemaAndTable("myschema", "mytable"), "notoverriddencolumn"))
        .isEqualTo("notoverriddencolumn");

    // Testing when chained name mapping does not give back any result.
    configuration.setDynamicNameMapping(new PreConfiguredNameMapping());
    assertThat(
            configuration.getColumnOverride(
                new SchemaAndTable("myschema", "mytable"), "notoverriddencolumn"))
        .isEqualTo("notoverriddencolumn");

    // Testing all other use-cases when letter case changing is in the end of the chain
    configuration.setDynamicNameMapping(
        new ChangeLetterCaseNameMapping(LetterCase.LOWER, Locale.ENGLISH));

    configuration.registerColumnOverride("mytable", "oldcolumn", "newcolumn");
    configuration.registerColumnOverride("mytable", "oldcolumn2", "newcolumn2");
    assertThat(
            configuration.getColumnOverride(new SchemaAndTable("myschema", "mytable"), "oldcolumn"))
        .isEqualTo("newcolumn");
    assertThat(
            configuration.getColumnOverride(
                new SchemaAndTable("myschema", "mytable"), "oldcolumn2"))
        .isEqualTo("newcolumn2");

    configuration.registerColumnOverride("myschema", "mytable", "oldcolumn", "newcolumnwithschema");
    configuration.registerColumnOverride(
        "myschema", "mytable", "oldcolumn2", "newcolumnwithschema2");
    assertThat(
            configuration.getColumnOverride(
                new SchemaAndTable("myschema", "mytable"), "oldcolumn2"))
        .isEqualTo("newcolumnwithschema2");
    assertThat(
            configuration.getColumnOverride(
                new SchemaAndTable("myschema", "mytable"), "notoverriddencolumn"))
        .isEqualTo("notoverriddencolumn");

    assertThat(configuration.getColumnOverride(new SchemaAndTable("myschema", "mytable"), "LOWER"))
        .isEqualTo("lower");
  }

  @Test
  public void npeWithNullParameterOfChainedNameMappingConstructor() {
    assertThrows(
        NullPointerException.class,
        () -> {
          new ChainedNameMapping((NameMapping[]) null);
        });
  }

  @Test
  public void npeWithNullElementInParameterOfChainedNameMappingConstructor() {
    assertThrows(
        NullPointerException.class,
        () -> {
          new ChainedNameMapping(new NameMapping[] {null});
        });
  }

  @Test
  public void numericOverriden() {
    var configuration = new Configuration(new H2Templates());
    configuration.registerNumeric(19, 0, BigInteger.class);
    assertThat(BigInteger.class)
        .isEqualTo(configuration.getJavaType(Types.NUMERIC, "", 19, 0, "", ""));
  }

  @Test
  public void numericOverriden2() {
    var configuration = new Configuration(new H2Templates());
    configuration.registerNumeric(18, 19, 0, 0, BigInteger.class);
    assertThat(BigInteger.class)
        .isEqualTo(configuration.getJavaType(Types.NUMERIC, "", 18, 0, "", ""));
    assertThat(BigInteger.class)
        .isEqualTo(configuration.getJavaType(Types.NUMERIC, "", 19, 0, "", ""));
  }

  @Test
  public void asLiteralIgnoresTypeRegisteredForTableColumn() {
    var configuration = new Configuration(new H2Templates());
    configuration.register("SURVEY", "NAME", new XMLAsStringType());

    assertThat(configuration.asLiteral(QSurvey.survey.name, "<a/>")).isEqualTo("'<a/>'");
  }
}
