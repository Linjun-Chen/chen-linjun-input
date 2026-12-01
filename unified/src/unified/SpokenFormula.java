// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders a complete spoken expression when the user formats the transcript. */
final class SpokenFormula {
    private static final String DIGITS = "零一二三四五六七八九";
    private static final String SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹";
    private static final String SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉";
    private static final String POWER_PREFIX = "的得地";
    private static final String NONZERO = "[一二两三四五六七八九]";
    private static final String INTEGER = "(?:[0-9]+|" + NONZERO + "?十" + NONZERO + "?|[" + DIGITS + "〇两])";
    private static final String[] ENGLISH_NUMBERS = {
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten"
    };
    private static final String ENGLISH_NUMBER = String.join("|", ENGLISH_NUMBERS);
    private static final String DECIMAL = "[.．点][0-9" + DIGITS + "〇]+";
    private static final String NUMBER = INTEGER + "(?:" + DECIMAL + ")?|" + ENGLISH_NUMBER;
    private static final Pattern HEADING = Pattern.compile("(?:公式|算式|方程)[ \\t]*(?:是|为|[:：])");
    private static final Pattern SPOKEN = Pattern.compile("[\\p{IsHan}]|[A-Za-z]{2,}");
    private static final Pattern ATOM = Pattern.compile("(" + NUMBER + ")(?![A-Za-z])"
        + "|圆周率|pi(?![A-Za-z])|π|[A-Za-z](?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEGATIVE = Pattern.compile("负|負|negative(?![A-Za-z])|[−-]", Pattern.CASE_INSENSITIVE);
    private static final Pattern RADICAL = Pattern.compile("根号|根號|square[ \\t]+root[ \\t]+of(?![A-Za-z])|√",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern POWER = Pattern.compile("(?:[" + POWER_PREFIX + "][ \\t]*)?(?:平方|立方|([负負−-]?[ \\t]*" + INTEGER + ")"
        + "[ \\t]*次方)|squared(?![A-Za-z])|cubed(?![A-Za-z])"
        + "|to[ \\t]+the[ \\t]+power[ \\t]+of[ \\t]+((?:negative[ \\t]+|[−-][ \\t]*)?(?:" + NUMBER + "))(?![A-Za-z])"
        + "|⁻?[" + SUPERSCRIPTS + "]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQUARE_SYMBOL = Pattern.compile("平方符[号號]|上[标標][ \\t]*[二2]|superscript[ \\t]+(?:two|2)",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CUBE_SYMBOL = Pattern.compile("立方符[号號]|上[标標][ \\t]*[三3]|superscript[ \\t]+(?:three|3)",
        Pattern.CASE_INSENSITIVE);
    private static final String INDEX_MARKER = "(?:下[标標][ \\t]*|subscript[ \\t]+)";
    private static final String INDEX_VALUE = "(?:" + INTEGER + "|" + ENGLISH_NUMBER + ")(?![A-Za-z0-9_])";
    private static final Pattern SUBSCRIPT = Pattern.compile(INDEX_MARKER + "(" + INDEX_VALUE + ")",
        Pattern.CASE_INSENSITIVE);
    private static final String WORD_START = "(?<![A-Za-z0-9_])";
    private static final String BEFORE_INDEX = "(?=[ \\t　]*" + INDEX_MARKER + INDEX_VALUE + ")";
    private static final Pattern INDEXED_LETTER = Pattern.compile(WORD_START + "[A-Za-z]" + BEFORE_INDEX,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INDEXED_B_HOMOPHONE = Pattern.compile(WORD_START + "(?:bee|be)" + BEFORE_INDEX,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern OPEN = Pattern.compile("左括[号號]|[（(]|(?:open|left)[ \\t]+parenthesis(?![A-Za-z])",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOSE = Pattern.compile("右括[号號]|[）)]|(?:close|right)[ \\t]+parenthesis(?![A-Za-z])",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CHINESE_FRACTION = Pattern.compile("(" + INTEGER + ")[ \\t　]*分之[ \\t　]*("
        + INTEGER + ")(?![0-9]|" + DECIMAL + ")");
    private static final List<String> DENOMINATORS = Arrays.asList("half", "third", "fourth", "fifth", "sixth",
        "seventh", "eighth", "ninth", "tenth");
    private static final Pattern ENGLISH_FRACTION = Pattern.compile("([0-9]+|" + ENGLISH_NUMBER
        + ")(?:[ \\t]+|[-‐‑])(half|halves|(?:quarter|"
        + String.join("|", DENOMINATORS.subList(1, DENOMINATORS.size())) + ")s?)(?![A-Za-z0-9_])",
        Pattern.CASE_INSENSITIVE);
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
        if (label.isEmpty()) {
            if (SQUARE_SYMBOL.matcher(input).matches()) return "²";
            if (CUBE_SYMBOL.matcher(input).matches()) return "³";
            Matcher subscript = SUBSCRIPT.matcher(input);
            if (subscript.matches()) {
                String rendered = scriptDigits(number(subscript.group(1)), SUBSCRIPTS);
                if (rendered != null) return rendered;
            }
            Matcher power = POWER.matcher(input);
            if (POWER_PREFIX.indexOf(input.charAt(0)) >= 0 && power.matches()) {
                String exponent = exponent(power);
                if (exponent != null) return exponent;
            }
        }
        SpokenFormula parser = new SpokenFormula(input);
        String rendered = parser.parse(true);
        return rendered != null && parser.hasMath && parser.at == input.length() ? label + rendered : text;
    }

    /** Offers a replacement only if another indexed letter anchors a complete expression. */
    static VoicePhraseHints.Change suggestIndexedLetter(String text) {
        if (text.length() > 160 || !INDEXED_LETTER.matcher(text).find()) return null;
        Matcher mistaken = INDEXED_B_HOMOPHONE.matcher(text);
        if (!mistaken.find()) return null;
        int start = mistaken.start();
        int end = mistaken.end();
        String spoken = mistaken.group();
        String letter = Character.isUpperCase(spoken.charAt(0)) ? "B" : "b";
        if (mistaken.find()) return null;
        String original = text.trim();
        if (!format(original).equals(original)) return null;
        String alternate = (text.substring(0, start) + letter + text.substring(end)).trim();
        if (format(alternate).equals(alternate)) return null;
        return new VoicePhraseHints.Change(start, end, spoken, letter);
    }

    private static final class Operand {
        final String text;
        final boolean fraction;

        Operand(String text, boolean fraction) {
            this.text = text;
            this.fraction = fraction;
        }

        String after(char operator) {
            boolean arithmetic = "+−×÷".indexOf(operator) >= 0;
            boolean multiplyOrDivide = operator == '×' || operator == '÷';
            return (arithmetic && text.startsWith("−")) || (multiplyOrDivide && fraction) ? "(" + text + ")" : text;
        }
    }

    private String parse(boolean allowComparison) {
        Operand first = operand();
        if (first == null) return null;
        StringBuilder result = new StringBuilder(first.text);
        Matcher operator;
        while ((operator = take(OPERATOR)) != null) {
            int group = 1;
            while (operator.group(group) == null) group++;
            if (group > 4) {
                if (!allowComparison) return null;
                allowComparison = false;
            }
            Operand next = operand();
            if (next == null) return null;
            char symbol = OPERATORS.charAt(group - 1);
            result.append(symbol).append(next.after(symbol));
            hasMath = true;
        }
        return result.toString();
    }

    private Operand operand() {
        boolean negative = take(NEGATIVE) != null;
        boolean radical = take(RADICAL) != null;
        boolean grouped = take(OPEN) != null;
        String base;
        boolean fraction = false;
        if (grouped) {
            String inside = parse(false);
            if (inside == null || take(CLOSE) == null) return null;
            base = "(" + inside + ")";
        } else {
            Matcher chinese = take(CHINESE_FRACTION);
            Matcher english = chinese == null ? take(ENGLISH_FRACTION) : null;
            if (chinese != null) {
                String denominator = number(chinese.group(1));
                if (denominator.matches("0+")) return null;
                base = number(chinese.group(2)) + "/" + denominator;
                fraction = true;
            } else if (english != null) {
                base = englishFraction(english);
                if (base == null) return null;
                fraction = true;
            } else {
                Matcher atom = take(ATOM);
                if (atom == null) return null;
                base = atom.group(1) == null ? atom.group() : number(atom.group(1));
                if (base.equalsIgnoreCase("pi") || base.equals("圆周率")) base = "π";
            }
        }
        Matcher subscript = take(SUBSCRIPT);
        if (subscript != null) {
            String index = scriptDigits(number(subscript.group(1)), SUBSCRIPTS);
            if (index == null) return null;
            base = (fraction ? "(" + base + ")" : base) + index;
            fraction = false;
        }
        Matcher power = take(POWER);
        if (power != null) {
            // A sign or radical combined with a power needs explicit grouping from the speaker.
            if (negative || radical) return null;
            String exponent = exponent(power);
            if (exponent == null) return null;
            base = (fraction ? "(" + base + ")" : base) + exponent;
        }
        hasMath |= grouped || fraction || radical || subscript != null || power != null;
        if (radical) base = "√" + (grouped || base.length() == 1 ? base : "(" + base + ")");
        return new Operand(negative ? "−" + base : base, fraction && !radical && power == null);
    }

    private Matcher take(Pattern pattern) {
        while (at < expression.length() && " \t　".indexOf(expression.charAt(at)) >= 0) at++;
        Matcher match = pattern.matcher(expression).region(at, expression.length());
        if (!match.lookingAt()) return null;
        at = match.end();
        return match;
    }

    private static String englishFraction(Matcher match) {
        String numerator = number(match.group(1));
        String noun = match.group(2).toLowerCase(Locale.ROOT);
        boolean plural = noun.endsWith("s");
        if (plural == numerator.equals("1")) return null;
        String singular = noun.equals("halves") ? "half" : plural ? noun.substring(0, noun.length() - 1) : noun;
        if (singular.equals("quarter")) singular = "fourth";
        return numerator + "/" + (DENOMINATORS.indexOf(singular) + 2);
    }

    private static String exponent(Matcher power) {
        String spoken = power.group().toLowerCase(Locale.ROOT);
        if (spoken.endsWith("平方") || spoken.equals("squared")) return "²";
        if (spoken.endsWith("立方") || spoken.equals("cubed")) return "³";
        String value = power.group(1) != null ? power.group(1) : power.group(2);
        if (value == null) return spoken;
        value = value.trim();
        Matcher sign = NEGATIVE.matcher(value);
        boolean negative = sign.lookingAt();
        String integer = number(negative ? value.substring(sign.end()).trim() : value);
        String script = scriptDigits(integer, SUPERSCRIPTS);
        return script == null ? null : negative ? "⁻" + script : script;
    }

    private static String scriptDigits(String integer, String alphabet) {
        if (!integer.matches("[0-9]{1,2}")) return null;
        StringBuilder result = new StringBuilder(integer.length());
        for (int index = 0; index < integer.length(); index++) {
            result.append(alphabet.charAt(integer.charAt(index) - '0'));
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
