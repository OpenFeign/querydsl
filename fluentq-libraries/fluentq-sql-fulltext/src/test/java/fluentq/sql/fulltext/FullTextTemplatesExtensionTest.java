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
package fluentq.sql.fulltext;

import static fluentq.sql.SQLDialects.findDialectsContributedBy;
import static fluentq.sql.SQLDialects.findRegisteredServiceClassNames;
import static org.assertj.core.api.Assertions.assertThat;

import fluentq.codegen.Extension;
import fluentq.sql.Configuration;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SQLiteTemplates;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FullTextTemplatesExtensionTest {

  @Test
  void registersForTheSupportedDialectsOnly() {
    assertThat(
            findDialectsContributedBy(
                new FullTextTemplatesExtension(),
                templates ->
                    Arrays.stream(FullTextOps.values())
                        .anyMatch(operator -> templates.getTemplate(operator) != null)))
        .containsExactlyInAnyOrder(
            MariaDBTemplates.class,
            MySQLTemplates.class,
            PostgreSQLTemplates.class,
            SQLServer2012Templates.class,
            SQLiteTemplates.class);
  }

  @Test
  void registersItsServicesWithServiceLoader() {
    assertThat(findRegisteredServiceClassNames(SQLTemplatesExtension.class))
        .contains(FullTextTemplatesExtension.class.getName());
    assertThat(findRegisteredServiceClassNames(Extension.class))
        .contains(SqlFullTextCodegenExtension.class.getName());
  }

  @Test
  void plainTemplatesDiscoverTheExtension() {
    var templates = new Configuration(new PostgreSQLTemplates()).getTemplates();

    assertThat(String.valueOf(templates.getTemplate(FullTextOps.TO_TSVECTOR)))
        .isEqualTo("to_tsvector({0})");
    assertThat(templates.getCustomTypes()).contains(TsVectorType.DEFAULT);
  }
}
