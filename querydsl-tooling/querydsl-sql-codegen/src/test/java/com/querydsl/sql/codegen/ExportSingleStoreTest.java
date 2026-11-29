package com.querydsl.sql.codegen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.contentOf;

import com.querydsl.sql.Connections;
import java.io.File;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("com.querydsl.core.testutil.SingleStore")
public class ExportSingleStoreTest {

  @TempDir File folder;

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initSingleStore();
  }

  @AfterAll
  public static void tearDownAfterClass() throws SQLException {
    Connections.close();
  }

  @Test
  public void export() throws SQLException {
    var config = new MetadataExporterConfigImpl();
    config.setSchemaPattern("querydsl");
    config.setPackageName("test");
    config.setTargetFolder(folder);
    config.setNamingStrategyClass(DefaultNamingStrategy.class);
    config.setExportForeignKeys(false);

    new MetaDataExporter(config).export(Connections.getConnection().getMetaData());

    var employee = new File(folder, "test/QEmployee.java");
    assertThat(employee).exists();
    assertThat(contentOf(employee))
        .contains("PrimaryKey<QEmployee> primary = createPrimaryKey(id)")
        .doesNotContain("ForeignKey");
    assertThat(new File(folder, "test/QSurvey.java")).exists();
  }
}
