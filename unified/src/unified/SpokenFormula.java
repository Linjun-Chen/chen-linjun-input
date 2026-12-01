// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders a complete spoken expression when the user formats the transcript. */
final class SpokenFormula {
    private static final String DIGITS = "零一二三四五六七八九";
    private static final String NONZERO = "[一二两三四五六七八九]";
    private static final String INTEGER = "(?:[0-9]+|" + NONZERO + "?十" + NONZERO + "?|[" + DIGITS + "〇两])";
    private static final String[] ENGLISH_NUMBERS = {
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten"
    };
    private static final String NUMBER = INTEGER + "(?:[.．点][0-9" + DIGITS + "〇]+)?|"
        + String.join("|", ENGLISH_NUMBERS);
    private static final Pattern HEADING = Pattern.compile("(?:公式|算式|方程)[ \\t]*(?:是|为|[:：])");
    private static final Pattern SPOKEN = Pattern.compile("[\\p{IsHan}]|[A-Za-z]{2,}");
    private static final Pattern ATOM = Pattern.compile("(" + NUMBER + ")(?![A-Za-z])"
        + "|圆周率|pi(?![A-Za-z])|π|[A-Za-z](?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEGATIVE = Pattern.compile("负|負|negative(?![A-Za-z])|[−-]", Pattern.CASE_INSENSITIVE);
    private static final Pattern RADICAL = Pattern.compile("根号|根號|square[ \\t]+root[ \\t]+of(?![A-Za-z])|√",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern POWER = Pattern.compile("(?:的[ \\t]*)?(?:平方|立方|(" + INTEGER + ")"
        + "[ \\t]*次方)|squared(?![A-Za-z])|cubed(?![A-Za-z])"
        + "|to[ \\t]+the[ \\t]+power[ \\t]+of[ \\t]+(" + NUMBER + ")(?![A-Za-z])"
        + "|[⁰¹²³⁴⁵⁶⁷⁸⁹]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPERATOR = Pattern.compile(
        "(加上?|plus(?![A-Za-z])|[+＋])"
        + "|(减去?|減去?|minus(?![A-Za-z])|[-−－])"
        + "|(乘以?|times(?![A-Za-z])|multiplied[ \\t]+by(?![A-Za-z])|[×*])"
        + "|(除以|divided[ \\t]+by(?![A-Za-z])|÷)"
        + "|(不等于|不等於|≠|!=)"
        + "|(大于(?:或)?等于|大於(?:或)?等於|不小于|不小於|>=|≥)"
        + "|(小于(?:或)?等于|小於(?:或)?等於|不大于|不大於|<=|≤)"
        + "|(等于|等於|equals(?![A-Za-z])|[=＝])"
        + "|(大于|大於|greater[ \\t]+than(?![A-Za-z])|>)"
        + "|(小于|小於|less[ \\t]+than(?![A-Za-z])|<)", Pattern.CASE_INSENSITIVE);
    private static final String OPERATORS = "+−×÷≠≥≤=><";

    private final String expression;
    private int at;
    private boolean hasMath;

    private SpokenFormula(String expression) {
        this.expression = expression;
    }

    static String format(String text) {
        // Whole expressions only. Units, paths, spoken explanations and incomplete formulas stay in prose.
        if (text.isEmpty() || text.length() > 160) return text;
        Matcher heading = HEADING.matcher(text);
        String label = heading.lookingAt() ? heading.group() + " " : "";
        int start = label.isEmpty() ? 0 : heading.end();
        int end = text.length();
        if ("。.．".indexOf(text.charAt(end - 1)) >= 0) end--;
        if (end <= start) return text;
        String input = text.substring(start, end);
        if (!SPOKEN.matcher(input).find()) return text;
        SpokenFormula parser = new SpokenFormula(input);
        String rendered = parser.parse();
        return rendered == null ? text : label + rendered;
    }

    private String parse() {
        String first = operand();
        if (first == null) return null;
        StringBuilder result = new StringBuilder(first);
        boolean comparison = false;
        Matcher operator;
        while ((operator = take(OPERATOR)) != null) {
            int group = 1;
            while (operator.group(group) == null) group++;
            if (comparison && group > 4) return null;
            comparison |= group > 4;
            String next = operand();
            if (next == null) return null;
            result.append(OPERATORS.charAt(group - 1));
            if (group <= 4 && next.startsWith("−")) result.append('(').append(next).append(')');
            else result.append(next);
            hasMath = true;
        }
        return hasMath && at == expression.length() ? result.toString() : null;
    }

    private String operand() {
        boolean negative = take(NEGATIVE) != null;
        boolean radical = take(RADICAL) != null;
        Matcher atom = take(ATOM);
        if (atom == null) return null;
        String base = atom.group(1) == null ? atom.group() : number(atom.group(1));
        if (base.equalsIgnoreCase("pi") || base.equals("圆周率")) base = "π";
        Matcher power = take(POWER);
        if (power != null) {
            // A sign or radical combined with a power needs explicit grouping from the speaker.
            if (negative || radical) return null;
            String exponent = exponent(power);
            if (exponent == null) return null;
            base += exponent;
        }
        hasMath |= radical || power != null;
        if (radical) base = base.length() == 1 ? "√" + base : "√(" + base + ")";
        return negative ? "−" + base : base;
    }

    private Matcher take(Pattern pattern) {
        while (at < expression.length() && " \t　".indexOf(expression.charAt(at)) >= 0) at++;
        Matcher match = pattern.matcher(expression).region(at, expression.length());
        if (!match.lookingAt()) return null;
        at = match.end();
        return match;
    }

    private static String exponent(Matcher power) {
        String spoken = power.group().toLowerCase(Locale.ROOT);
        if (spoken.endsWith("平方") || spoken.equals("squared")) return "²";
        if (spoken.endsWith("立方") || spoken.equals("cubed")) return "³";
        String value = power.group(1) != null ? power.group(1) : power.group(2);
        if (value == null) return spoken;
        String integer = number(value);
        if (!integer.matches("[0-9]{1,2}")) return null;
        StringBuilder result = new StringBuilder(integer.length());
        for (int index = 0; index < integer.length(); index++) {
            result.append("⁰¹²³⁴⁵⁶⁷⁸⁹".charAt(integer.charAt(index) - '0'));
        }
        return result.toString();
    }

    private static String number(String value) {
        for (int index = 0; index < ENGLISH_NUMBERS.length; index++) {
            if (value.equalsIgnoreCase(ENGLISH_NUMBERS[index])) return Integer.toString(index);
        }
        int tens = value.indexOf('十');
        StringBuilder result = new StringBuilder(value.length());
        if (tens >= 0) {
            result.append(tens == 0 ? '1' : digit(value.charAt(tens - 1)));
            if (value.length() == tens + 1 || "点.．".indexOf(value.charAt(tens + 1)) >= 0) result.append('0');
        }
        for (int index = tens + 1; index < value.length(); index++) {
            char current = value.charAt(index);
            result.append("点.．".indexOf(current) >= 0 ? '.' : digit(current));
        }
        return result.toString();
    }

    private static char digit(char value) {
        if (value == '两') return '2';
        if (value == '〇') return '0';
        int digit = DIGITS.indexOf(value);
        return digit >= 0 ? (char) ('0' + digit) : value;
    }
}
