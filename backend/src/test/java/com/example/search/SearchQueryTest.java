package com.example.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchQueryTest {

    @Test
    void appliesDefaultsWhenParametersAreMissing() {
        SearchQuery q = SearchQuery.parse(null, null, null, null);
        assertThat(q.prefix()).isEmpty();
        assertThat(q.category()).isNull();
        assertThat(q.page()).isZero();
        assertThat(q.size()).isEqualTo(20);
    }

    @Test
    void trimsAndLowercasesQueryAndCategory() {
        SearchQuery q = SearchQuery.parse("  ALPHA ", " TOOLS ", "1", "2");
        assertThat(q.prefix()).isEqualTo("alpha");
        assertThat(q.category()).isEqualTo(Category.TOOLS);
        assertThat(q.offset()).isEqualTo(2);
    }

    @Test
    void acceptsQueryOfExactlyMaxLengthAfterTrim() {
        String eighty = "a".repeat(80);
        assertThat(SearchQuery.parse("  " + eighty + "  ", null, null, null).prefix()).hasSize(80);
    }

    @ParameterizedTest(name = "q={0} category={1} page={2} size={3}")
    @CsvSource(nullValues = "null", value = {
            "null, TO,    null, null",   // unknown category
            "null, tools, null, null",   // category is case-sensitive
            "null, null,  -1,   null",
            "null, null,  1001, null",
            "null, null,  abc,  null",
            "null, null,  null, 0",
            "null, null,  null, 101",
            "null, null,  null, ten",
            "null, null,  1.5,  null",
    })
    void rejectsInvalidParameters(String q, String category, String page, String size) {
        assertThatThrownBy(() -> SearchQuery.parse(q, category, page, size))
                .isInstanceOf(InvalidSearchException.class);
    }

    @Test
    void rejectsQueryLongerThan80Characters() {
        assertThatThrownBy(() -> SearchQuery.parse("a".repeat(81), null, null, null))
                .isInstanceOf(InvalidSearchException.class)
                .hasMessageContaining("80");
    }

    @Test
    void acceptsBoundaryValues() {
        SearchQuery q = SearchQuery.parse(null, null, "1000", "100");
        assertThat(q.page()).isEqualTo(1000);
        assertThat(q.size()).isEqualTo(100);
        assertThat(SearchQuery.parse(null, null, "0", "1").size()).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({
            "alpha,  alpha%",
            "a+b,    a+b%",
            "'.*',   '.*%'",
            "50%,    50\\%%",
            "a_b,    a\\_b%",
            "'',     '%'",
    })
    void likePatternTreatsUserInputLiterally(String input, String expected) {
        assertThat(SearchQuery.parse(input, null, null, null).likePattern()).isEqualTo(expected);
    }

    @Test
    void likePatternEscapesTheEscapeCharacter() {
        assertThat(SearchQuery.parse("a\\b", null, null, null).likePattern()).isEqualTo("a\\\\b%");
    }
}
