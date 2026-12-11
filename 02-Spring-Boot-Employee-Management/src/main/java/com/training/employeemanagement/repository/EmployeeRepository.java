package com.training.employeemanagement.repository;

import com.training.employeemanagement.model.Employee;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface EmployeeRepository extends MongoRepository<Employee, Integer> {
    boolean existsByEmail(String email);
    boolean existsByEmailAndEmployeeIdNot(String email, Integer employeeId);
    boolean existsByMobileNumber(String mobileNumber);
    boolean existsByMobileNumberAndEmployeeIdNot(String mobileNumber, Integer employeeId);
    List<Employee> findByDepartment(String department);
    List<Employee> findByEmploymentType(String employmentType);
}
