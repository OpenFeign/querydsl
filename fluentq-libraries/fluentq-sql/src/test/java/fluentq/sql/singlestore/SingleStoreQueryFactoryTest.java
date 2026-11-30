package fluentq.sql.singlestore;

import static org.assertj.core.api.Assertions.assertThat;

import fluentq.sql.SQLExpressions;
import fluentq.sql.SQLQuery;
import fluentq.sql.SingleStoreTemplates;
import fluentq.sql.domain.QSurvey;
import java.sql.Connection;
import java.util.function.Supplier;
import org.easymock.EasyMock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class SingleStoreQueryFactoryTest {

  private SingleStoreQueryFactory queryFactory;

  @BeforeEach
  public void setUp() {
    Supplier<Connection> connectionSupplier =
        () -> EasyMock.<Connection>createNiceMock(Connection.class);
    queryFactory = new SingleStoreQueryFactory(SingleStoreTemplates.DEFAULT, connectionSupplier);
  }

  @Test
  public void select() {
    assertThat(queryFactory.select(QSurvey.survey.id).from(QSurvey.survey))
        .isInstanceOf(SQLQuery.class)
        .hasToString("select SURVEY.ID\nfrom SURVEY SURVEY");
  }

  @Test
  public void insertVariants() {
    assertThat(queryFactory.insertIgnore(QSurvey.survey))
        .hasToString("insert ignore into SURVEY\nvalues ()");
    assertThat(
            queryFactory.insertOnDuplicateKeyUpdate(
                QSurvey.survey, SQLExpressions.set(QSurvey.survey.name, "B")))
        .hasToString("insert into SURVEY\nvalues () on duplicate key update SURVEY.NAME = ?");
    assertThat(queryFactory.replace(QSurvey.survey)).hasToString("replace into SURVEY\nvalues ()");
  }
}
