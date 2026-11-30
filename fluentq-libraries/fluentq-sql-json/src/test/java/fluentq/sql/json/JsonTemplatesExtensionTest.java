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
package fluentq.sql.json;

import static fluentq.sql.SQLDialects.findDialectsContributedBy;
import static fluentq.sql.SQLDialects.findRegisteredServiceClassNames;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import fluentq.codegen.Extension;
import fluentq.sql.Configuration;
import fluentq.sql.H2Templates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SQLiteTemplates;
import fluentq.sql.json.types.JsonNodeType;
import org.junit.jupiter.api.Test;

class JsonTemplatesExtensionTest {

  @Test
  void registersForTheSupportedDialectsOnly() {
    assertThat(
            findDialectsContributedBy(
                new JsonTemplatesExtension(),
                templates -> templates.getTemplate(JsonOps.OBJECT) != null))
        .containsExactlyInAnyOrder(
            H2Templates.class,
            MariaDBTemplates.class,
            MySQLTemplates.class,
            OracleTemplates.class,
            PostgreSQLTemplates.class,
            SQLServer2012Templates.class,
            SQLiteTemplates.class);
  }

  @Test
  void registersItsServicesWithServiceLoader() {
    assertThat(findRegisteredServiceClassNames(SQLTemplatesExtension.class))
        .contains(JsonTemplatesExtension.class.getName());
    assertThat(findRegisteredServiceClassNames(Extension.class))
        .contains(JsonSupport.class.getName(), SqlJsonCodegenExtension.class.getName());
  }

  @Test
  void plainTemplatesDiscoverTheExtension() {
    var templates = new Configuration(new PostgreSQLTemplates()).getTemplates();

    assertThat(String.valueOf(templates.getTemplate(JsonOps.OBJECT)))
        .isEqualTo("jsonb_build_object({0})");
    assertThat(templates.getCustomTypes())
        .filteredOn(type -> type.getReturnedClass().equals(JsonNode.class))
        .containsExactly(JsonNodeType.POSTGRESQL);
  }
}
