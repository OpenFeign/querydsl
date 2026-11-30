package com.querydsl.example.dto;

import lombok.Data;
import org.geolatte.geom.Geometry;

@Data
public class Supplier {

  private Long id;

  private String code;

  private String name;

  private Geometry<?> location;
}
