package com.codearena.backend.persistence;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.problem.TestCase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "test_cases")
public class TestCaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "problem_id", nullable = false)
    private long problemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private TestCaseVisibility visibility;

    @Column(name = "input_data", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String inputData;

    @Column(name = "expected_output", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String expectedOutput;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected TestCaseJpaEntity() {}

    static TestCaseJpaEntity fromDomain(TestCase testCase) {
        TestCaseJpaEntity entity = new TestCaseJpaEntity();
        entity.id = testCase.id() > 0 ? testCase.id() : null;
        entity.problemId = testCase.problemId();
        entity.visibility = testCase.visibility();
        entity.inputData = testCase.input();
        entity.expectedOutput = testCase.expectedOutput();
        entity.sortOrder = testCase.sortOrder();
        entity.active = testCase.active();
        return entity;
    }

    TestCase toDomain() {
        return new TestCase(
                id, problemId, visibility, inputData, expectedOutput, sortOrder, active);
    }
}
