package com.training.employeemanagement.service;

import com.training.employeemanagement.model.DatabaseSequence;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class SequenceGeneratorService {
    private final MongoOperations mongo;

    public SequenceGeneratorService(MongoOperations mongo) {
        this.mongo = mongo;
    }

    /** Atomically increases the counter and returns the new value. */
    public int next(String name) {
        DatabaseSequence sequence = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(name)),
                new Update().inc("value", 1),
                FindAndModifyOptions.options().returnNew(true).upsert(true),
                DatabaseSequence.class);
        return sequence.getValue();
    }
}
