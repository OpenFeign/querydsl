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
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import fluentq.core.types.Operator;
import fluentq.core.types.dsl.Expressions;
import fluentq.sql.domain.QSurvey;
import fluentq.sql.types.CurrencyType;
import fluentq.sql.types.LocaleType;
import fluentq.sql.types.StringType;
import java.sql.Types;
import java.util.Currency;
import java.util.Locale;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

public class SQLTemplatesExtensionTest {

  enum TestOps implements Operator {
    SHOUT,
    WHISPER;

    @Override
    public Class<?> getType() {
      return String.class;
    }
  }

  static class DiscoveredDialectTemplates extends H2Templates {

    public static Builder builder() {
      return new Builder() {
        @Override
        protected SQLTemplates build(char escape, boolean quote) {
          return new DiscoveredDialectTemplates();
        }
      };
    }
  }

  static class SubclassDialectTemplates extends H2Templates {

    SubclassDialectTemplates() {
      add(TestOps.SHOUT, "subclass({0})");
    }
  }

  public static final class DiscoveredExtension implements SQLTemplatesExtension {

    @Override
    public void register(Registry registry) {
      registry.registerDialect(
          DiscoveredDialectTemplates.class, c -> c.add(TestOps.SHOUT, "discovered({0})"));
    }
  }

  private static SQLTemplatesExtension createDialectExtension(
      Class<? extends SQLTemplates> dialect,
      Consumer<SQLTemplatesExtension.Contribution> contribution) {
    return registry -> registry.registerDialect(dialect, contribution);
  }

  private static String getConfiguredTemplate(SQLTemplates templates, Operator operator) {
    var template = new Configuration(templates).getTemplates().getTemplate(operator);
    return template == null ? null : template.toString();
  }

  @Test
  void discoveredExtensionsApplyToPlainTemplates() {
    assertThat(getConfiguredTemplate(new DiscoveredDialectTemplates(), TestOps.SHOUT))
        .isEqualTo("discovered({0})");
  }

  @Test
  void withoutDiscoveredExtensionsSkipsDiscoveredOnes() {
    assertThat(
            getConfiguredTemplate(
                DiscoveredDialectTemplates.builder().withoutDiscoveredExtensions().build(),
                TestOps.SHOUT))
        .isNull();
  }

  @Test
  void explicitExtensionWinsOverDiscoveredOne() {
    var templates =
        DiscoveredDialectTemplates.builder()
            .withExtensions(
                createDialectExtension(
                    DiscoveredDialectTemplates.class, c -> c.add(TestOps.SHOUT, "explicit({0})")))
            .build();

    assertThat(getConfiguredTemplate(templates, TestOps.SHOUT)).isEqualTo("explicit({0})");
  }

  @Test
  void templatesWithoutConfigurationDoNotSeeExtensions() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "shout({0})")))
            .build();

    assertThat(templates.getTemplate(TestOps.SHOUT)).isNull();
    assertThat(getConfiguredTemplate(templates, TestOps.SHOUT)).isEqualTo("shout({0})");
  }

  @Test
  void replacingTheTemplatesOfAConfigurationAppliesExtensions() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "shout({0})")))
            .build();
    var configuration = new Configuration(SQLTemplates.DEFAULT);
    configuration.setTemplates(templates);

    assertThat(String.valueOf(configuration.getTemplates().getTemplate(TestOps.SHOUT)))
        .isEqualTo("shout({0})");
  }

  @Test
  void replacingTheTemplatesOfAConfigurationRegistersExtensionCustomTypes() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(
                    H2Templates.class, c -> c.addCustomType(new TaggedLocaleType())))
            .build();
    var configuration = new Configuration(SQLTemplates.DEFAULT);
    configuration.setTemplates(templates);

    assertThat(configuration.asLiteral(Locale.ENGLISH)).isEqualTo("locale('en')");
  }

  @Test
  void nearestRegisteredSuperclassWins() {
    SQLTemplatesExtension extension =
        registry ->
            registry
                .registerDialect(MySQLTemplates.class, c -> c.add(TestOps.SHOUT, "mysql({0})"))
                .registerDialect(MariaDBTemplates.class, c -> c.add(TestOps.SHOUT, "mariadb({0})"))
                .excludeDialect(SingleStoreTemplates.class);

    assertThat(
            getConfiguredTemplate(
                MySQLTemplates.builder().withExtensions(extension).build(), TestOps.SHOUT))
        .isEqualTo("mysql({0})");
    assertThat(
            getConfiguredTemplate(
                MariaDBTemplates.builder().withExtensions(extension).build(), TestOps.SHOUT))
        .isEqualTo("mariadb({0})");
    assertThat(
            getConfiguredTemplate(
                SingleStoreTemplates.builder().withExtensions(extension).build(), TestOps.SHOUT))
        .isNull();
    assertThat(
            getConfiguredTemplate(
                H2Templates.builder().withExtensions(extension).build(), TestOps.SHOUT))
        .isNull();
  }

  @Test
  void multipleExtensionsCombine() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "shout({0})")),
                createDialectExtension(
                    H2Templates.class,
                    c -> c.add(TestOps.WHISPER, "whisper({0})").addCustomType(new LocaleType())))
            .build();
    var configuration = new Configuration(templates);

    assertThat(getConfiguredTemplate(templates, TestOps.SHOUT)).isEqualTo("shout({0})");
    assertThat(getConfiguredTemplate(templates, TestOps.WHISPER)).isEqualTo("whisper({0})");
    assertThat(configuration.getTemplates().getCustomTypes())
        .extracting(type -> (Object) type.getReturnedClass())
        .containsExactly(Locale.class);
  }

  @Test
  void twoExtensionsContributingTheSameOperatorFailEveryTime() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "a({0})")),
                createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "b({0})")))
            .build();

    assertThatIllegalStateException()
        .isThrownBy(() -> new Configuration(templates))
        .withMessageContaining("SHOUT")
        .withMessageContaining(H2Templates.class.getName());
    assertThatIllegalStateException()
        .isThrownBy(() -> new Configuration(templates))
        .withMessageContaining("SHOUT");
  }

  @Test
  void twoExtensionsContributingTheSameTypeFail() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(H2Templates.class, c -> c.addCustomType(new CurrencyType())),
                createDialectExtension(H2Templates.class, c -> c.addCustomType(new CurrencyType())))
            .build();

    assertThatIllegalStateException()
        .isThrownBy(() -> new Configuration(templates))
        .withMessageContaining(Currency.class.getName());
  }

  @Test
  void lastRegistrationWinsWithinOneExtension() {
    var lastCurrencyType = new CurrencyType(Types.CHAR);
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(
                    H2Templates.class,
                    c ->
                        c.add(TestOps.SHOUT, "first({0})")
                            .add(TestOps.SHOUT, "last({0})")
                            .addCustomType(new CurrencyType())
                            .addCustomType(lastCurrencyType)))
            .build();

    assertThat(getConfiguredTemplate(templates, TestOps.SHOUT)).isEqualTo("last({0})");
    assertThat(templates.getCustomTypes()).containsExactly(lastCurrencyType);
  }

  @Test
  void subclassPatternsWinOverExtensionPatterns() {
    var templates = new SubclassDialectTemplates();
    var builder =
        new SQLTemplates.Builder() {
          @Override
          protected SQLTemplates build(char escape, boolean quote) {
            return templates;
          }
        };
    builder
        .withExtensions(
            createDialectExtension(H2Templates.class, c -> c.add(TestOps.SHOUT, "extension({0})")))
        .build();

    assertThat(getConfiguredTemplate(templates, TestOps.SHOUT)).isEqualTo("subclass({0})");
  }

  @Test
  void tableOverridesReachTheConfiguration() {
    var originalTable = new SchemaAndTable("public", "geometry_columns");
    var overriddenTable = new SchemaAndTable("sys", "geometry_columns");
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(
                    H2Templates.class, c -> c.addTableOverride(originalTable, overriddenTable)))
            .build();

    assertThat(new Configuration(templates).getOverride(originalTable)).isEqualTo(overriddenTable);
  }

  @Test
  void columnTypesBindOnlyTheMatchingColumns() {
    var survey = QSurvey.survey;
    var configuration =
        new Configuration(
            H2Templates.builder()
                .withExtensions(
                    createDialectExtension(
                        H2Templates.class,
                        c ->
                            c.bindTypeToColumns(
                                new UpperStringType(), path -> path.equals(survey.name))))
                .build());

    assertThat(configuration.asLiteral(survey.name, "x")).isEqualTo("upper('x')");
    assertThat(configuration.asLiteral(survey.name2, "x")).isEqualTo("'x'");
    assertThat(configuration.asLiteral("x")).isEqualTo("'x'");
    assertThat(configuration.getTemplates().getCustomTypes()).isEmpty();
  }

  @Test
  void constantsTakeTheColumnTypeOfThePathTheyAreComparedWith() {
    var survey = QSurvey.survey;
    var configuration =
        new Configuration(
            H2Templates.builder()
                .withExtensions(
                    createDialectExtension(
                        H2Templates.class,
                        c ->
                            c.bindTypeToColumns(
                                new UpperStringType(), path -> path.equals(survey.name))))
                .build());
    var query =
        new SQLQuery<Void>(configuration)
            .select(survey.id)
            .from(survey)
            .where(survey.name.eq("x"), survey.name2.eq("y"));

    assertThat(query.getSQL().getSQL())
        .endsWith("where SURVEY.NAME = upper(?) and SURVEY.NAME2 = ?");

    query.setUseLiterals(true);
    assertThat(query.getSQL().getSQL())
        .endsWith("where SURVEY.NAME = upper('x') and SURVEY.NAME2 = 'y'");
  }

  @Test
  void constantsOfColumnTypeOperatorsTakeTheColumnType() {
    var survey = QSurvey.survey;
    var configuration =
        new Configuration(
            H2Templates.builder()
                .withExtensions(
                    createDialectExtension(
                        H2Templates.class,
                        c ->
                            c.add(TestOps.SHOUT, "shout({0})")
                                .bindTypeToColumns(
                                    new UpperStringType(), path -> false, TestOps.SHOUT)))
                .build());

    var sql =
        new SQLQuery<Void>(configuration)
            .select(Expressions.stringOperation(TestOps.SHOUT, Expressions.constant("x")))
            .from(survey)
            .where(survey.name.eq("y"))
            .getSQL()
            .getSQL();

    assertThat(sql).startsWith("select shout(upper(?))").endsWith("where SURVEY.NAME = ?");
  }

  @Test
  void configuringSameTemplatesTwiceRegistersCustomTypesOnce() {
    var templates =
        H2Templates.builder()
            .withExtensions(
                createDialectExtension(
                    H2Templates.class,
                    c -> c.add(TestOps.SHOUT, "shout({0})").addCustomType(new LocaleType())))
            .build();
    new Configuration(templates);

    assertThat(new Configuration(templates).getTemplates().getCustomTypes()).hasSize(1);
  }

  static class UpperStringType extends StringType {

    UpperStringType() {
      super(Types.OTHER);
    }

    @Override
    public String getLiteral(String value) {
      return "upper('" + value + "')";
    }

    @Override
    public String getParameterTemplate(String value) {
      return "upper({0})";
    }
  }

  static class TaggedLocaleType extends LocaleType {

    TaggedLocaleType() {
      super(Types.OTHER);
    }

    @Override
    public String getLiteral(Locale value) {
      return "locale('" + value + "')";
    }
  }
}
