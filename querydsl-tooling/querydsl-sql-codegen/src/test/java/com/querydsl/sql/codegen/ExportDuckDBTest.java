package com.querydsl.sql.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.Connections;
import com.querydsl.sql.codegen.support.TypeMapping;
import java.io.File;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("com.querydsl.core.testutil.DuckDB")
public class ExportDuckDBTest extends ExportBaseTest {

  @TempDir File keysFolder;

  @TempDir File mappingsFolder;

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initDuckDB();
    Connections.getStatement()
        .execute(
            "create table ACCOUNT (ID hugeint primary key, BALANCE ubigint, EXTERNAL_ID uuid)");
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

    var employeeQueryTypeSource =
        Files.readString(new File(keysFolder, "test/QEmployee.java").toPath());
    assertThat(employeeQueryTypeSource)
        .contains("createPrimaryKey(id)")
        .contains("createForeignKey(superiorId, \"ID\")")
        .contains("NumberPath<Integer> superiorId")
        .contains("DatePath<java.sql.Date> datefield");
  }

  @Test
  public void export_withTypeMappings() throws Exception {
    var config = new MetadataExporterConfigImpl();
    config.setSchemaPattern(getSchemaPattern());
    config.setPackageName("test");
    config.setTargetFolder(mappingsFolder);
    config.setNamingStrategyClass(DefaultNamingStrategy.class);
    config.setTypeMappings(
        List.of(
            new TypeMapping("ACCOUNT", "ID", "java.math.BigInteger"),
            new TypeMapping("ACCOUNT", "BALANCE", "java.math.BigInteger"),
            new TypeMapping("ACCOUNT", "EXTERNAL_ID", "java.util.UUID")));

    exportTo(config);

    var accountQueryTypeSource =
        Files.readString(new File(mappingsFolder, "test/QAccount.java").toPath());
    assertThat(accountQueryTypeSource)
        .contains("NumberPath<java.math.BigInteger> id")
        .contains("NumberPath<java.math.BigInteger> balance")
        .contains("SimplePath<java.util.UUID> externalId");
  }

  private static void exportTo(MetadataExporterConfigImpl config) throws SQLException {
    new MetaDataExporter(config).export(Connections.getConnection().getMetaData());
  }
}
