package com.tiandiyuntu.mapserver.util.http.parser;


import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Collection;
import java.util.Enumeration;
import java.util.Locale;

public class TokenList {

    private TokenList() {
        // Utility class. Hide default constructor.
    }


    /**
     * Parses an enumeration of header values of the form 1#token, forcing all parsed values to lower case.
     *
     * @param inputs     The headers to parse
     * @param collection The Collection (usually a list or a set) to which the parsed tokens should be added
     *
     * @return {@code true} if the header values were parsed cleanly and at least one token was found, otherwise
     *             {@code false} (e.g. if a non-token value was encountered)
     *
     * @throws IOException If an I/O error occurs reading the header
     */
    public static boolean parseTokenList(Enumeration<String> inputs, Collection<String> collection) throws IOException {
        boolean result = true;
        while (inputs.hasMoreElements()) {
            String nextHeaderValue = inputs.nextElement();
            if (nextHeaderValue != null) {
                if (!parseTokenList(new StringReader(nextHeaderValue), collection)) {
                    result = false;
                }
            }
        }
        return result;
    }


    /**
     * Parses a header of the form 1#token, forcing all parsed values to lower case.
     *
     * @param input      The header to parse
     * @param collection The Collection (usually a list or a set) to which the parsed tokens should be added
     *
     * @return {@code true} if the header values were parsed cleanly and at least one token was found, otherwise
     *             {@code false} (e.g. if a non-token value was encountered)
     *
     * @throws IOException If an I/O error occurs reading the header
     */
    public static boolean parseTokenList(Reader input, Collection<String> collection) throws IOException {
        boolean invalid = false;
        boolean valid = false;

        do {
            String element = HttpParser.readToken(input);
            if (element == null) {
                // No token found. Could be empty element (which is OK for
                // 1#token - see RFC 7230 section 7) or a non-token.
                if (HttpParser.skipConstant(input, ",") != SkipResult.FOUND) {
                    // Non-token element, skip to the next one
                    invalid = true;
                    HttpParser.skipUntil(input, 0, ',');
                }
                continue;
            }

            if (element.isEmpty()) {
                // EOF after empty element
                break;
            }

            SkipResult skipResult = HttpParser.skipConstant(input, ",");
            if (skipResult == SkipResult.EOF) {
                // EOF
                valid = true;
                collection.add(element.toLowerCase(Locale.ENGLISH));
                break;
            } else if (skipResult == SkipResult.FOUND) {
                valid = true;
                collection.add(element.toLowerCase(Locale.ENGLISH));
            } else {
                // Not a token - ignore it
                invalid = true;
                HttpParser.skipUntil(input, 0, ',');
            }
        } while (true);

        // Only return true if at least one valid token was read and no invalid
        // elements were found
        return valid && !invalid;
    }
}