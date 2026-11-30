package com.querydsl.example.dao;

import com.querydsl.example.dto.Customer;
import fluentq.core.types.Predicate;
import java.util.List;

public interface CustomerDao {

  Customer findById(long id);

  List<Customer> findAll(Predicate... where);

  Customer save(Customer c);

  long count();

  void delete(Customer p);
}
