package com.github.irybov.web.misc;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RestPage<T>(
    List<T> content, 
    Pageable pageable, 
    boolean isLast, 
    int totalPages, 
    long totalElements, 
    int size, 
    int number, 
    List<SortOrderDto> sort, 
    boolean isFirst,
    int numberOfElements,
    boolean isEmpty
    ) {

    public RestPage(Page<T> page) {
        this(
            page.getContent(),
            page.getPageable(),
            page.isLast(),
            page.getTotalPages(),
            page.getTotalElements(),
            page.getSize(),
            page.getNumber(),
            page.getSort().stream()
            .map(order -> new SortOrderDto(order.getProperty(), order.getDirection().name()))
            .collect(Collectors.toList()),
            page.isFirst(),
            page.getNumberOfElements(),
            page.isEmpty()
        );
    }
    public record SortOrderDto(String property, String direction) {}
}