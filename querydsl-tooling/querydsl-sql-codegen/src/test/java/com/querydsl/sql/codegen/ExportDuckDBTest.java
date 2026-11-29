package com.querydsl.sql.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.Connections;
import java.io.File;
import java.nio.file.Files;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("com.querydsl.core.testutil.DuckDB")
public class ExportDuckDBTest extends ExportBaseTest {

  @TempDir File keysFolder;

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initDuckDB();
  }

  @Override
  protected String getSchemaPattern() {
    return "main";
  }

  @Test
  public void export_withKeys() throws Exception {
    var config = new MetadataExporterConfigImpl();
    config.setSchemaPattern(getSchemaPattern());
    config.setPackageName("test");
    config.setTargetFolder(keysFolder);
    config.setNamingStrategyClass(DefaultNamingStrategy.class);

    exportTo(config);

    var employee = Files.readString(new File(keysFolder, "test/QEmployee.java").toPath());
    assertThat(employee)
        .contains("createPrimaryKey(id)")
        .contains("createForeignKey(superiorId, \"ID\")")
        .contains("NumberPath<Integer> superiorId")
        .contains("DatePath<java.sql.Date> datefield");
  }

  private static void exportTo(MetadataExporterConfigImpl config) throws SQLException {
    new MetaDataExporter(config).export(Connections.getConnection().getMetaData());
  }
}
