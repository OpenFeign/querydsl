package com.querydsl.example.dao;

import com.querydsl.example.dto.Supplier;
import fluentq.core.types.Predicate;
import java.util.List;

public interface SupplierDao {

  Supplier findById(long id);

  List<Supplier> findAll(Predicate... where);

  Supplier save(Supplier s);

  long count();

  void delete(Supplier s);
}
