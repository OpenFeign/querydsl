package com.querydsl.example.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;
import lombok.Data;

@Data
public class Product {

  private Long id;

  private String name;

  private String otherProductDetails;

  private Double price;

  private JsonNode attributes;

  private float[] embedding;

  private Supplier supplier;

  private Set<ProductL10n> localizations;
}
