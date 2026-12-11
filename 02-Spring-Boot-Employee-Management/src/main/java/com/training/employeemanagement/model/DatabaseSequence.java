package com.training.employeemanagement.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Holds the last employeeId that was issued, so IDs stay 1, 2, 3... after a restart. */
@Document(collection = "database_sequences")
public class DatabaseSequence {
    @Id
    private String id;
    private int value;

    public int getValue() { return value; }
}
