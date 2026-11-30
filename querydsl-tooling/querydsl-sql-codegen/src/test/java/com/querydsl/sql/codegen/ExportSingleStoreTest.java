package com.querydsl.sql.codegen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.contentOf;

import com.querydsl.sql.Connections;
import java.io.File;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.SingleStore")
public class ExportSingleStoreTest extends ExportBaseTest {

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initSingleStore();
  }

  @Override
  protected String getSchemaPattern() {
    return "querydsl";
  }

  @Test
  public void exportsPrimaryKeysWithoutForeignKeys() throws SQLException {
    export();

    var employee = new File(folder, "test/QEmployee.java");
    assertThat(employee).exists();
    assertThat(contentOf(employee))
        .contains("PrimaryKey<QEmployee> primary = createPrimaryKey(id)")
        .doesNotContain("ForeignKey");
    assertThat(new File(folder, "test/QSurvey.java")).exists();
  }
}
