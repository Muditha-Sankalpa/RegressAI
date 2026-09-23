package com.regressai.dataset;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.assertj.core.api.Assertions.assertThat;

class CsvParserTest {

    @Test
    void excludesConstantColumnsFromRegressableNumericColumns() throws IOException {
        // EmployeeCount never varies -> perfectly collinear with the intercept,
        // would make (X'X) singular the moment it's included in any model.
        String csv = """
                Age,EmployeeCount,MonthlyIncome
                29,1,5993
                31,1,4890
                45,1,7500
                """;

        ParsedCsv parsed = CsvParser.parse(new StringReader(csv));

        assertThat(parsed.allHeaders()).containsExactly("Age", "EmployeeCount", "MonthlyIncome");
        assertThat(parsed.numericHeaders()).containsExactly("Age", "MonthlyIncome");
        assertThat(parsed.numericColumns()).doesNotContainKey("EmployeeCount");
    }

    @Test
    void stripsAUtf8BomFromTheFirstHeaderOnly() throws IOException {
        String csv = "﻿Age,Salary\n29,5993\n31,4890\n45,7500\n";

        ParsedCsv parsed = CsvParser.parse(new StringReader(csv));

        assertThat(parsed.allHeaders()).containsExactly("Age", "Salary");
        assertThat(parsed.numericHeaders()).containsExactly("Age", "Salary");
        assertThat(parsed.numericColumns().get("Age")).containsExactly(29, 31, 45);
    }

    @Test
    void nonNumericColumnsArePreservedForPreviewButNotRegressable() throws IOException {
        String csv = """
                Department,Salary
                Sales,5993
                Research,4890
                """;

        ParsedCsv parsed = CsvParser.parse(new StringReader(csv));

        assertThat(parsed.allHeaders()).contains("Department");
        assertThat(parsed.numericHeaders()).containsExactly("Salary");
        assertThat(parsed.rawRows().get(0)).containsExactly("Sales", "5993");
    }
}
