package com.querydsl.example;

import fluentq.jpa.spring.repository.FluentQJpaRepository;
import java.util.List;

public interface CustomerRepository extends FluentQJpaRepository<Customer, Long> {

  QCustomer C = new QCustomer("c");

  default List<Customer> findByLastName(String lastName) {
    return select(C).from(C).where(C.lastName.eq(lastName)).fetch();
  }

  default Customer findById(long id) {
    return select(C).from(C).where(C.id.eq(id)).fetchOne();
  }

  @Override
  default List<Customer> findAll() {
    return select(C).from(C).fetch();
  }
}
