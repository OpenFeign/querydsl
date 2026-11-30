package com.querydsl.example.dao;

import com.querydsl.example.dto.Order;
import fluentq.core.types.Predicate;
import java.util.List;

public interface OrderDao {

  Order findById(long id);

  List<Order> findAll(Predicate... where);

  Order save(Order order);

  long count();

  void delete(Order p);
}
