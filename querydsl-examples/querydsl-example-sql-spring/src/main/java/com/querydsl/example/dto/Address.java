package com.querydsl.example.dto;

import fluentq.sql.json.JsonEntity;
import lombok.Data;

@Data
public class Address implements JsonEntity {

  private Long id;

  private String street, zip, town, state, country;

  private String otherDetails;
}
