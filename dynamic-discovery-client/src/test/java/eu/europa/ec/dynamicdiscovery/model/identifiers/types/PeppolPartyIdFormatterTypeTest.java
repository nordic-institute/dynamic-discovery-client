/*
 * #%L
 * dynamic-discovery-cli
 * %%
 * Copyright (C) 2016 - 2023 European Commission | eDelivery | Dynamic Discovery Client
 * %%
 * Licensed under the LGPL, Version 2.1 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * [PROJECT_HOME]\license\lgpl2-1\license.txt or https://www.gnu.org/licenses/old-licenses/lgpl-2.1.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */
package eu.europa.ec.dynamicdiscovery.model.identifiers.types;

import org.hamcrest.CoreMatchers;
import org.hamcrest.MatcherAssert;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.apache.commons.lang3.StringUtils.*;
import static org.junit.jupiter.api.Assertions.*;

class PeppolPartyIdFormatterTypeTest {


    PeppolPartyIdFormatterType testInstance = new PeppolPartyIdFormatterType.Builder().build();

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'Valid formatter for scheme -lowercase', iso6523-actorid-upis, true",
            "'Valid formatter for scheme - uppercase', ISO6523-ACTORID-UPIS, true",
            "'Valid formatter for scheme - mixed case', iso6523-ACTORID-upis, true",
            "'Valid formatter for scheme - trim spaces',' iso6523-actorid-upis ', true",
            "'Null scheme',, false",
            "'Empty scheme','', false",
            "'urn scheme', urn:justice:si, false",
            "'invalid scheme', invalid-scheme, false"
    })
    void testIsTypeByScheme(String testName, String schemaPart, boolean isValidPartyId) {
        System.out.println("Running test: " + testName);
        boolean result = testInstance.isSchemeValid(schemaPart);
        assertEquals(isValidPartyId, result);
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'Valid peppol party identifier', iso6523-actorid-upis::0002:12345, true",
            "'Valid peppol party identifier - trim spaces', ' iso6523-actorid-upis::0002:12345 ', true",
            "'Valid peppol party identifier - mixed case scheme', Iso6523-Actorid-Upis::0002:12345, true",
            "'No schema', ::0002:12345, false",
            "'urn scheme', urn:justice:si:1123445, false",
            "'invalid scheme', invalid-scheme:12345, false"
    })
    void testIsType(String testName, String toParseIdentifier, boolean isValidPartyId) {
        System.out.println("Running test: " + testName);
        boolean result = testInstance.isType(toParseIdentifier);
        assertEquals(isValidPartyId, result);
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'Valid peppol party identifier', iso6523-actorid-upis, 0002:12345",
            "'Valid peppol party identifier - trim spaces', ' iso6523-actorid-upis ', ' 0002:12345 '",
            "'Valid peppol party identifier - mixed case scheme', Iso6523-Actorid-Upis, 0002:12345"
    })
    void testFormat(String testName, String schemaPart, String idPart) {


        String result = testInstance.format(schemaPart, idPart);
        String resultNoDelimiterForNullSchema = testInstance.format(schemaPart, idPart, true);

        String schema = trimToEmpty(schemaPart);
        assertEquals(schema + "::" + trim(idPart), result);

        assertEquals((isEmpty(schema) ? "" : schema + "::") + trim(idPart), resultNoDelimiterForNullSchema);
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'Party identifier with numbers', iso6523-actorid-upis::0002:12345, iso6523-actorid-upis, 0002:12345",
            "'Party identifier with letters ', iso6523-actorid-upis::0088:aaBCd, iso6523-actorid-upis, 0088:aaBCd",
            "'Party identifier with special characters ', iso6523-actorid-upis::0088:test.-_~end, iso6523-actorid-upis, 0088:test.-_~end",
    })
    void testParsePositiveUseCases(String testName, String toParseIdentifier, String schemaPart, String idPart) {
        System.out.println("Running test: " + testName);
        String[] result = testInstance.parse(toParseIdentifier);
        assertNotNull(result);
        assertEquals(2, result.length);
        assertEquals(schemaPart, result[0]);
        assertEquals(idPart, result[1]);
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'Party identifier with numbers', iso6523-actorid-upis::0002:12345, 0002:12345",
            "'Party identifier with letters ', iso6523-actorid-upis::0088:aaBCd,  0088:aaBCd",
            "'Party identifier with special characters ', iso6523-actorid-upis::0088:test.-_~end,  0088:test.-_~end",
    })
    void testValidateValuePositiveUseCases(String testName, String toParseIdentifier, String idPart) {
        System.out.println("Running test: " + testName);
        assertDoesNotThrow(() -> testInstance.validateValue(idPart, toParseIdentifier));
    }

    @ParameterizedTest(name = "{index}: {0}")
    @CsvSource({
            "'To big ICD code (5 digits)', iso6523-actorid-upis::00002:12345, 00002:12345,  java.lang.IllegalArgumentException, 'Identifier value [00002:12345] is illegal.'",
            "'To small ICD code (3 digits)', iso6523-actorid-upis::0002:12345, 002:12345,  java.lang.IllegalArgumentException, 'Identifier value [002:12345] is illegal.'",
            "'Invalid ICD code (letters)', iso6523-actorid-upis::0A002:12345, 0A02:12345,  java.lang.IllegalArgumentException, 'Identifier value [0A02:12345] is illegal.'",
            "'Invalid characters in identifier part', iso6523-actorid-upis::0002:12#45, 0002:12#45,  java.lang.IllegalArgumentException, 'Identifier value [0002:12#45] is illegal.'",
            "'To big identifier part', iso6523-actorid-upis::0002:12345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890, 0002:12345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890,  java.lang.IllegalArgumentException, 'A identifier value MUST NOT exceed 135 characters!'",
            "'Empty identifier value part', iso6523-actorid-upis::0002:, 0002:,  java.lang.IllegalArgumentException, 'Identifier value [0002:] is illegal.'",

    })
    void testValidateNegativeUseCases(String testName, String toParseIdentifier, String idPart, Class errorClass, String containsErrorMessage) {
        System.out.println("Running test: " + testName);
        Throwable result = assertThrows(errorClass, () -> testInstance.validateValue(idPart, toParseIdentifier));
        MatcherAssert.assertThat(result.getMessage(), CoreMatchers.containsString(containsErrorMessage));
    }
}