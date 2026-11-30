package com.querydsl.example.dao;

import static com.querydsl.example.sql.QSupplier.supplier;
import static fluentq.core.types.Projections.bean;

import com.querydsl.example.dto.Supplier;
import fluentq.core.types.Predicate;
import fluentq.core.types.QBean;
import fluentq.sql.SQLQueryFactory;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class SupplierDaoImpl implements SupplierDao {

  @Autowired SQLQueryFactory queryFactory;

  final QBean<Supplier> supplierBean = bean(Supplier.class, supplier.all());

  @Override
  public Supplier findById(long id) {
    var suppliers = findAll(supplier.id.eq(id));
    return suppliers.isEmpty() ? null : suppliers.get(0);
  }

  @Override
  public List<Supplier> findAll(Predicate... where) {
    return queryFactory.select(supplierBean).from(supplier).where(where).fetch();
  }

  @Override
  public Supplier save(Supplier s) {
    if (s.getId() == null) {
      var id =
          queryFactory
              .insert(supplier)
              .set(supplier.code, s.getCode())
              .set(supplier.name, s.getName())
              .set(supplier.location, s.getLocation())
              .executeWithKey(supplier.id);
      s.setId(id);
    } else {
      queryFactory
          .update(supplier)
          .set(supplier.code, s.getCode())
          .set(supplier.name, s.getName())
          .set(supplier.location, s.getLocation())
          .where(supplier.id.eq(s.getId()))
          .execute();
    }

    return s;
  }

  @Override
  public long count() {
    return queryFactory.from(supplier).fetchCount();
  }

  @Override
  public void delete(Supplier s) {
    queryFactory.delete(supplier).where(supplier.id.eq(s.getId())).execute();
  }
}
