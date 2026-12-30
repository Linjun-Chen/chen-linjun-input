// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders complete spoken expressions when the user formats the transcript. */
final class SpokenFormula {
    private static final String DIGITS = "零一二三四五六七八九";
    private static final String SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹";
    private static final String SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉";
    private static final String POWER_LETTERS = "in";
    private static final String POWER_GLYPHS = "ⁱⁿ";
    private static final String INDEX_LETTERS = "aehijklmnoprstuvx";
    private static final String INDEX_GLYPHS = "ₐₑₕᵢⱼₖₗₘₙₒₚᵣₛₜᵤᵥₓ";
    private static final String PLACE_UNITS = "十百千";
    private static final int[] PLACE_VALUES = {10, 100, 1000};
    private static final String POWER_PREFIX = "的得地";
    private static final String NONZERO = "[一二两三四五六七八九]";
    private static final String ZERO = "[零〇]";
    private static final String TEENS = "十" + NONZERO + "?";
    private static final String TENS = NONZERO + TEENS;
    private static final String ANY_TENS = NONZERO + "?" + TEENS;
    private static final String HUNDREDS = NONZERO + "百(?:" + TENS + "|" + ZERO + NONZERO + ")?";
    private static final String THOUSANDS = NONZERO + "千(?:" + HUNDREDS + "|" + ZERO
        + "(?:" + ANY_TENS + "|" + NONZERO + "))?";
    private static final String UNDER_TEN_THOUSAND = THOUSANDS + "|" + HUNDREDS + "|" + ANY_TENS + "|" + NONZERO;
    private static final String LARGE_UNIT_COEFFICIENT = "(?:[1-9][0-9]{0,3}|" + UNDER_TEN_THOUSAND + ")";
    private static final String TEN_THOUSANDS = LARGE_UNIT_COEFFICIENT + "万(?:" + THOUSANDS + "|" + ZERO
        + "(?:" + HUNDREDS + "|" + ANY_TENS + "|" + NONZERO + "))?";
    private static final String HUNDRED_MILLIONS = LARGE_UNIT_COEFFICIENT + "亿"
        + "(?:" + TEN_THOUSANDS + "|" + ZERO + "(?:" + TEN_THOUSANDS + "|" + UNDER_TEN_THOUSAND + "))?";
    private static final String INTEGER = "(?:" + HUNDRED_MILLIONS + "|" + TEN_THOUSANDS + "|[0-9]+"
        + "|" + UNDER_TEN_THOUSAND + "|" + ZERO + ")";
    private static final List<String> ENGLISH_NUMBERS = Arrays.asList(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"
    );
    private static final List<String> ENGLISH_TENS = Arrays.asList(
        "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    );
    private static final List<String> ENGLISH_ORDINALS = Arrays.asList(
        "zeroth", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth",
        "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth", "seventeenth",
        "eighteenth", "nineteenth"
    );
    private static final List<String> ENGLISH_ORDINAL_TENS = Arrays.asList(
        "twentieth", "thirtieth", "fortieth", "fiftieth", "sixtieth", "seventieth", "eightieth", "ninetieth"
    );
    private static final String ENGLISH_SPACE = "[ \\t]+";
    private static final String ENGLISH_TENS_SEPARATOR = ENGLISH_SPACE + "|[-‐‑]";
    private static final String NUMERIC_ORDINAL_VALUE = "(?:0|[1-9][0-9]{0,3})";
    private static final List<String> ORDINAL_SUFFIXES = Arrays.asList("th", "st", "nd", "rd");
    private static final String ORDINAL_SUFFIX = String.join("|", ORDINAL_SUFFIXES);
    private static final Pattern NUMERIC_ORDINAL = Pattern.compile("(" + NUMERIC_ORDINAL_VALUE + ")(" + ORDINAL_SUFFIX + ")");
    private static final String POWER_ORDINAL = NUMERIC_ORDINAL_VALUE + "(?:" + ORDINAL_SUFFIX + ")|"
        + String.join("|", ENGLISH_ORDINALS) + "|" + String.join("|", ENGLISH_ORDINAL_TENS)
        + "|(?:" + String.join("|", ENGLISH_TENS) + ")(?:" + ENGLISH_TENS_SEPARATOR + ")(?:"
        + String.join("|", ENGLISH_ORDINALS.subList(1, 10)) + ")";
    private static final String ENGLISH_NONZERO_DIGIT = String.join("|", ENGLISH_NUMBERS.subList(1, 10));
    private static final String ENGLISH_BELOW_HUNDRED = "(?:(?:" + String.join("|", ENGLISH_TENS)
        + ")(?:(?:" + ENGLISH_TENS_SEPARATOR + ")(?:" + ENGLISH_NONZERO_DIGIT + "))?|"
        + String.join("|", ENGLISH_NUMBERS.subList(1, ENGLISH_NUMBERS.size())) + ")";
    private static final String ENGLISH_REMAINDER = ENGLISH_SPACE + "(?:and" + ENGLISH_SPACE + ")?";
    private static final String ENGLISH_HUNDREDS = "(?:a|[1-9]|" + ENGLISH_NONZERO_DIGIT + ")" + ENGLISH_SPACE
        + "hundred(?:" + ENGLISH_REMAINDER + "(?:" + ENGLISH_BELOW_HUNDRED + "|[1-9][0-9]?))?";
    private static final String ENGLISH_BELOW_THOUSAND = "(?:" + ENGLISH_HUNDREDS + "|" + ENGLISH_BELOW_HUNDRED + ")";
    private static final String ENGLISH_PLACE_GROUP = "(?:" + ENGLISH_BELOW_THOUSAND + "|[1-9][0-9]{0,2})";
    private static final String ENGLISH_THOUSANDS = englishScale("thousand", ENGLISH_PLACE_GROUP);
    private static final String ENGLISH_MILLIONS =
        englishScale("million", ENGLISH_THOUSANDS + "|" + ENGLISH_PLACE_GROUP);
    private static final String ENGLISH_BILLIONS =
        englishScale("billion", ENGLISH_MILLIONS + "|" + ENGLISH_THOUSANDS + "|" + ENGLISH_PLACE_GROUP);
    private static final String ENGLISH_INTEGER = "(?:" + ENGLISH_BILLIONS + "|" + ENGLISH_MILLIONS + "|" + ENGLISH_THOUSANDS + "|"
        + ENGLISH_BELOW_THOUSAND + "|zero)";
    private static final String ENGLISH_FRACTION_DIGIT = "(?:zero|oh|" + ENGLISH_NONZERO_DIGIT + ")";
    private static final String ENGLISH_DECIMAL_POINT = ENGLISH_SPACE + "point" + ENGLISH_SPACE;
    private static final String ENGLISH_DECIMAL = "(?:" + ENGLISH_DECIMAL_POINT + ENGLISH_FRACTION_DIGIT
        + "(?:" + ENGLISH_SPACE + ENGLISH_FRACTION_DIGIT + ")*)?";
    private static final String DECIMAL = "[.．点][0-9" + DIGITS + "〇]+";
    private static final String NUMBER = ENGLISH_INTEGER + ENGLISH_DECIMAL + "|" + INTEGER + "(?:" + DECIMAL + ")?";
    private static final String FORMULA_NAME = "(?:公式|算式|方程)";
    private static final String FORMULA_LABEL = FORMULA_NAME + "[ \\t]*(?:[是为](?:[ \\t]*[:：])?|[:：])"
        + "|方程式(?:[ \\t]*(?:[是为](?:[ \\t]*[:：])?|[:：]))?";
    private static final Pattern HEADING = Pattern.compile(FORMULA_LABEL);
    private static final String MEASUREMENT_HEADING_END = "(?:[ \\t]*[:：,，.]|(?=[ \\t]))";
    private static final Pattern ENERGY_RESULT_HEADING = Pattern.compile(
        "(?:(?:(?:kinetic|potential|thermal|electrical)[ \\t]+)?energy"
        + "(?:[ \\t]+(?:calculation|measurement|reading|result))?|work[ \\t]+done)"
        + "(?:[ \\t]+in[ \\t]+((?:kilo)?joules?|kJ|Js?))?" + MEASUREMENT_HEADING_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern JEWEL_COUNT_HEADING = Pattern.compile(
        "(?:jewel(?:ry|lery)[ \\t]+inventory|gem[ \\t]+count)" + MEASUREMENT_HEADING_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern JOULE_WORD = Pattern.compile("(?<![A-Za-z])joule(s?)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern JEWEL_WORD = Pattern.compile("(?<![A-Za-z])jewel(s?)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNCLEAR_JOULE = Pattern.compile(
        "(?<![A-Za-z])(?:gels|gals|jals|jars|jarls|jos|gerals|ges|jowls|chals)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_JOULE = Pattern.compile("(?<![A-Za-z])(?:(?i:joules?)|J)$");
    private static final Pattern FORMULA_PAUSE = Pattern.compile("[ \\t　]*[，,]");
    private static final String MERGED_TEN = "1(?=[1-9](?![0-9]))|十(?=" + NONZERO + "(?![十百千万]))";
    private static final Pattern MISHEARD_HEADING = Pattern.compile("(" + FORMULA_NAME + ")[ \\t　]*"
        + "(?:(" + MERGED_TEN + ")|[式使失])");
    private static final Pattern LITERAL_NOTE = Pattern.compile("故意|照抄|照录|原样|错题|错误|错例|反例");
    private static final Pattern COPYING_WRONG_EXAMPLE = Pattern.compile(
        "(?:照抄|照录|原样)[^。！？；;\\r\\n]{0,16}(?:错题|错例|[反返]例)[^。！？；;\\r\\n]{0,8}$");
    private static final Pattern BLANK_MULTIPLIER = Pattern.compile(
        "(?:乘数|这个空|这一项|这一处|空白)(?:先|请)?(?:留空|空着|留着|不用填|不要填)");
    private static final Pattern ONE_OR_TEN = Pattern.compile("(?<![.0-9])(?:10|1)(?![.0-9])");
    private static final String NUMBER_CHARS = "0-9零〇一二三四五六七八九两十百千万亿.．点";
    private static final Pattern MISHEARD_SCALE = Pattern.compile("(?<![" + NUMBER_CHARS
        + "])(?:10|十|(1|一))亿(?![" + NUMBER_CHARS + "])");
    private static final String REVIEW_NUMBER_CHARS = NUMBER_CHARS + "０-９億";
    private static final Pattern MISHEARD_POWER_MULTIPLICATION = Pattern.compile("(?<=[" + REVIEW_NUMBER_CHARS
        + "])次方程[ \\t　]*(?:[，,][ \\t　]*)?(?=[0-9０-９零〇一二三四五六七八九两十百千万亿億负負左(（])");
    private static final Pattern INSERTED_ONE = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])[2-9]1[1-9](?![" + REVIEW_NUMBER_CHARS + "])");
    private static final Pattern SPOKEN_TENS = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])[二三四五六七八九]十[一二三四五六七八九](?![" + REVIEW_NUMBER_CHARS + "])");
    private static final Pattern SPOKEN_HUNDREDS = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])[二两三四五六七八九]百一?十[一二三四五六七八九](?![" + REVIEW_NUMBER_CHARS + "])");
    private static final String POSSIBLE_HUNDREDS = "[2-9]1[0-9]";
    private static final Pattern FRACTION_INSERTED_ONE = Pattern.compile(
        "(?<=/)" + POSSIBLE_HUNDREDS + "(?![" + REVIEW_NUMBER_CHARS + "])"
        + "|(?<![" + REVIEW_NUMBER_CHARS + "])" + POSSIBLE_HUNDREDS + "(?=/)");
    private static final Pattern SPOKEN_FRACTION_TENS = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])[二三四五六七八九]十[一二三四五六七八九]?(?![" + REVIEW_NUMBER_CHARS + "])");
    private static final Pattern SPOKEN_FRACTION_HUNDREDS = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])[二两三四五六七八九]百一?十[一二三四五六七八九]?(?![" + REVIEW_NUMBER_CHARS + "])");
    private static final Pattern MALFORMED_NUMBER = Pattern.compile("(?<![" + REVIEW_NUMBER_CHARS
        + "])(?:[时時]|十[0０]|([亿億]))(?![" + REVIEW_NUMBER_CHARS + "])"
        + "|(乘以)(?=[ \\t　]*(?:等[于於]|[=＝]))");
    private static final String REVIEW_VALUE = "−?[0-9]{1,12}(?:\\.[0-9]{1,6})?";
    private static final String REVIEW_OPERANDS = "(" + REVIEW_VALUE + ")([²³⁴])?"
        + "(?:([+−×÷])\\(?(" + REVIEW_VALUE + ")(?:/(" + REVIEW_VALUE + "))?\\)?)?";
    private static final Pattern REVIEW_EQUALITY = Pattern.compile(REVIEW_OPERANDS + "="
        + "(" + REVIEW_VALUE + ")(?:/(" + REVIEW_VALUE + "))?");
    private static final Pattern BARE_H_RESULT = Pattern.compile(
        "\\b(?:equals|equal[ \\t]+to)[ \\t]+h[。.．]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LETTER_EQUALITY = Pattern.compile(REVIEW_OPERANDS + "=[Hh]");
    private static final Pattern POWER_EQUALITY =
        Pattern.compile("[0-9]{1,12}(?:\\.[0-9]{1,6})?⁻?[" + SUPERSCRIPTS + "]{1,2}=" + REVIEW_VALUE);
    private static final Pattern ENGLISH_SCALE = Pattern.compile("\\b(?:hundred|thousand)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ENGLISH_MATH_WORD = Pattern.compile("(?<![A-Za-z])"
        + "(?:plus|minus|times|divided|equals?|squared|cubed|power|hundred|thousand|million|billion|root|"
        + String.join("|", ENGLISH_ORDINALS) + ")(?![A-Za-z])", Pattern.CASE_INSENSITIVE);
    private static final Pattern ENGLISH_GROUPED_INTEGER =
        Pattern.compile("(?<![0-9.,])[1-9][0-9]{0,2}(?:,[0-9]{3})+(?![0-9]|,[0-9])");
    private static final Pattern ENGLISH_SHORT_EQUALITY =
        Pattern.compile("[ \\t]+is[ \\t]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_RESULT_ORDINAL = Pattern.compile(
        "(?:\\bequals?|等[于於]|[=＝])[ \\t　]*(" + String.join("|", ENGLISH_ORDINALS.subList(0, 11)) + ")[。.．]?$",
        Pattern.CASE_INSENSITIVE);
    private static final String SPOKEN_BINARY = "(?:plus|minus|times|divided)(?![A-Za-z])";
    private static final Pattern JOINED_ENGLISH_OPERATOR = Pattern.compile(
        "^([0-9]{1,12}|" + String.join("|", ENGLISH_NUMBERS) + ")(?=" + SPOKEN_BINARY + ")",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern MIXED_DIGIT_WORD = Pattern.compile(
        "^([0-9])([a-z]{2,4})(?=" + ENGLISH_SPACE + SPOKEN_BINARY + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXTRA_OPERAND_L = Pattern.compile(
        "^([0-9]{1,12})l(?=" + ENGLISH_SPACE + "(?i:" + SPOKEN_BINARY + "))");
    private static final Pattern REVIEW_WHOLE = Pattern.compile("−?[0-9]{1,12}");
    private static final String NOTE_FOLLOWUP = "(?:最后|随后|接着)[ \\t　]*(?:再[ \\t　]*)?"
        + "(?:把|填|写|抄|画|读|记下|核对|检查|验算|保留|标)";
    private static final String EQUATION_FOLLOWUP = "(?:最后|随后|接着|然后)[ \\t　]*(?=[\\p{IsHan}A-Za-z])"
        + "|(?<![A-Za-z])(?i:then|afterwards?|next)[ \\t]+(?=[A-Za-z])";
    private static final String CHECK_FOLLOWUP = "(?:先|再)[ \\t　]*(?:核对|检查)";
    private static final String RESULT_FOLLOWUP = "(?:把|将)[ \\t　]*(?:结果|答案|算式|它)[ \\t　]*"
        + "(?:圈|框|写|抄|填|记|标)";
    private static final String NEXT_FOLLOWUP = "下(?:[一1]?行|[一1][题步])[ \\t　]*(?:请[ \\t　]*)?"
        + "(?:留空|写|抄|看|读|画|核对|检查|继续)";
    private static final String WRITE_FOLLOWUP = "(?:抄|记)在(?=[\\p{IsHan}])|核对(?:一下)?(?:符号|小数点|答案|结果)";
    private static final String KNOWN_FOLLOWUP = NOTE_FOLLOWUP + "|" + RESULT_FOLLOWUP
        + "|" + NEXT_FOLLOWUP + "|" + CHECK_FOLLOWUP + "|" + WRITE_FOLLOWUP;
    private static final Pattern JOINED_FOLLOWUP = Pattern.compile("(?:[，,][ \\t　]*)?(?:"
        + KNOWN_FOLLOWUP + "|" + EQUATION_FOLLOWUP + ")");
    private static final Pattern PROSE_PAUSE = Pattern.compile("[，,][ \\t　]*(?=[\\p{IsHan}A-Za-z])");
    private static final Pattern SPELLED_EQUALITY = Pattern.compile("等[于於]|[=＝]");
    private static final Pattern JOINED_PROSE = Pattern.compile(
        "(?:[\\p{IsHan}]{2,12}(?:在|已经|正在|仍然|保持|需要)"
        + "|(?:旁边|左右两边|[左右上下前后]边|[上下前后]面)[贴写画放留摆标])(?=[\\p{IsHan}]{2})");
    private static final Pattern QUANTITY_SUFFIX = Pattern.compile(
        "(?:(?:平方|立方)?(?:公[里尺分斤]|千[米克]|毫[米克升]|厘[米升]|分米|微[米克升]|纳米)"
        + "|美元|美金|港元|欧元|英镑|人民币|分钟|小时|季度|平方米|平方英[尺寸]|摄氏度|华氏度|"
        + "[元块米克升秒分天年月日岁角度个份张页件台套只组倍号人本行段颗条枚])");
    private static final Pattern QUANTITY_RANGE = Pattern.compile(
        "(?:到|至|和|或|[~～–])[ \\t　]*(?:" + NUMBER + ")");
    private static final Pattern PLACED_NOTE = Pattern.compile(
        "[\\p{IsHan}]{2,8}[扣夹夾加贴貼粘印盖蓋搁擱放挂掛标標画畫写寫摆擺留刻压壓]在(?=[\\p{IsHan}]{2})");
    private static final Pattern SYMBOLIC_OPERAND = Pattern.compile(
        "(?:[这這那另某]一?[个個]?)?(?:[数數][字值式量]?|未知|[变變]量|系[数數]|常[数數]"
        + "|字母|[正负負大小][数數]|[分小][数數]|根[号號]|表[达達]式|[结結]果)");
    private static final Pattern NOTE_BOUNDARY = Pattern.compile("[。！？?；;\\r\\n]|!(?!=)"
        + "|(?:[，,][ \\t　]*)?(?=(?:" + FORMULA_LABEL + "))"
        + "|[，,](?=[ \\t　]*(?:请|然后|另外|接下来|下一|再(?:看|写|把)|记在|我们|继续|"
        + KNOWN_FOLLOWUP + "))");
    private static final Pattern SPOKEN = Pattern.compile("[\\p{IsHan}]|[A-Za-z]{2,}");
    private static final String GREEK_LETTER = "[Α-Ωα-ω]";
    private static final Map<String, Character> GREEK_NAMES = greekNames();
    private static final Pattern SPOKEN_GREEK = Pattern.compile(
        "(?:(capital|uppercase|lowercase)[ \\t]+|([大小][写寫])[ \\t　]*)?("
        + String.join("|", GREEK_NAMES.keySet()) + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    private static final Pattern GREEK_FORMULA_CUE =
        Pattern.compile("[0-9" + SUPERSCRIPTS + SUBSCRIPTS + POWER_GLYPHS + INDEX_GLYPHS + "=≈≠≥≤<>√∛!]");
    private static final String UNIT_END = "(?![\\p{IsLatin}0-9_])";
    private static final Map<String, String> UNIT_NAMES = unitNames();
    private static final String UNIT_SYMBOLS = String.join("|", new LinkedHashSet<>(UNIT_NAMES.values()));
    private static final Pattern UNIT = Pattern.compile("((?i:" + String.join("|", UNIT_NAMES.keySet())
        + ")|" + UNIT_SYMBOLS + "|[µμ]m|[µμ]s)" + UNIT_END);
    private static final Pattern UNIT_PREFIX =
        Pattern.compile("平方|立方|(?i:square|cubic)[ \\t]+");
    private static final Pattern UNIT_SUFFIX =
        Pattern.compile("平方|立方|²|³|(?i:squared|cubed)" + UNIT_END);
    private static final Pattern UNIT_PER = Pattern.compile("每|/|(?i:per|over)" + UNIT_END);
    private static final Pattern UNIT_TIMES = Pattern.compile("[·⋅×]|乘(?:以)?|(?i:times)" + UNIT_END);
    private static final String LATIN_END = "(?![A-Za-z0-9_])";
    private static final String CHINESE_LETTER_LABEL = "(?:英文)?字母[ \\t　]*";
    private static final String LETTER_INTRO = "[ \\t　]*(?:的[ \\t　]*)?";
    private static final String LETTER_LABEL = LETTER_INTRO + "(?:" + CHINESE_LETTER_LABEL + ")?";
    private static final String ENGLISH_LETTER_LABEL = "[ \\t]+(?:letter[ \\t]+)?";
    private static final String ENGLISH_LOWERCASE_CUE = "lower[ \\t-]*case" + ENGLISH_LETTER_LABEL;
    private static final String ENGLISH_UPPERCASE_CUE = "(?:upper[ \\t-]*case|capital)" + ENGLISH_LETTER_LABEL;
    private static final String LOWERCASE_CUE = "(?:小[写寫]" + LETTER_LABEL + "|" + ENGLISH_LOWERCASE_CUE + ")";
    private static final String UPPERCASE_CUE = "(?:大[写寫]" + LETTER_LABEL + "|" + ENGLISH_UPPERCASE_CUE + ")";
    private static final String LATIN_CASE_CUE = "(?:" + LOWERCASE_CUE + "|" + UPPERCASE_CUE + ")";
    private static final String EXPLICIT_COEFFICIENT_CASE = "[ \\t]+(?=" + LATIN_CASE_CUE + "[A-Za-z]" + LATIN_END + ")";
    private static final Pattern ABBREVIATED_COEFFICIENT = Pattern.compile(
        "^f" + EXPLICIT_COEFFICIENT_CASE, Pattern.CASE_INSENSITIVE);
    private static final Pattern MANDARIN_COEFFICIENT_HOMOPHONE = Pattern.compile(
        "^[轻輕无無][ \\t　]*(?=[小大][写寫]" + LETTER_INTRO + CHINESE_LETTER_LABEL
        + "[A-Za-z]" + LATIN_END + ")");
    private static final Pattern MISHEARD_NUMERATOR = Pattern.compile(
        "^n[ \\t]+(?=divided[ \\t]+by\\b)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MIXED_COEFFICIENT_WORD = Pattern.compile(
        "^([0-9])([a-z]{2,4})(?=" + EXPLICIT_COEFFICIENT_CASE + ")", Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> MANDARIN_LETTER_NAMES = mandarinLetterNames();
    private static final Pattern NAMED_MANDARIN_LETTER = Pattern.compile(
        "([小大][写寫]" + LETTER_INTRO + CHINESE_LETTER_LABEL + ")("
            + String.join("|", MANDARIN_LETTER_NAMES.keySet()) + ")");
    private static final Map<String, String> ENGLISH_LETTER_NAMES = englishLetterNames();
    private static final Pattern NAMED_ENGLISH_LETTER = Pattern.compile(
        "(\\b(?:" + ENGLISH_LOWERCASE_CUE + "|" + ENGLISH_UPPERCASE_CUE + "))("
            + String.join("|", ENGLISH_LETTER_NAMES.keySet()).replace(" ", ENGLISH_SPACE) + ")" + LATIN_END,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern PAUSED_CASE_COEFFICIENT = Pattern.compile(
        "(" + INTEGER + ")[ \\t　]*[、，,][ \\t　]*(?=[小大][写寫]" + LETTER_LABEL + "[A-Za-z]" + LATIN_END + ")");
    private static final String ALGEBRA_EXPRESSION = "[0-9A-Za-z.()+−×÷/⁻" + SUPERSCRIPTS + "]+";
    private static final Pattern ALGEBRA_EQUALITY = Pattern.compile(
        "(?=[^=]*[A-Za-z])" + ALGEBRA_EXPRESSION + "=" + REVIEW_VALUE);
    private static final Pattern CASED_ALGEBRA_EQUATION = Pattern.compile(
        "(?=.*[A-Za-z])" + ALGEBRA_EXPRESSION + "=" + ALGEBRA_EXPRESSION);
    private static final Pattern NAMED_LETTER_POWER = Pattern.compile("[A-Za-z]⁻?[" + SUPERSCRIPTS + POWER_GLYPHS + "]+");
    private static final Pattern LOWERCASE_LABEL = Pattern.compile(LOWERCASE_CUE, Pattern.CASE_INSENSITIVE);
    private static final Pattern ATOM = Pattern.compile("(" + NUMBER + ")(?:(?![A-Za-z])"
        + "|(?=(?-i:" + UNIT_SYMBOLS + ")" + UNIT_END + "))"
        + "|" + GREEK_LETTER + "|(?:(" + LATIN_CASE_CUE + ")|" + CHINESE_LETTER_LABEL + ")?([A-Za-z])"
        + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final String COEFFICIENT_LETTER =
        "(?:(?:(?<caseCue>" + LATIN_CASE_CUE + ")|" + CHINESE_LETTER_LABEL + ")(?<named>[A-Za-z])"
            + "|(?<bare>[xyz]))" + LATIN_END;
    private static final Pattern COEFFICIENT_TERM = Pattern.compile(
        "(?<value>" + NUMBER + ")(?:(?<![A-Za-z])[ \\t　]*|[ \\t　]+)" + COEFFICIENT_LETTER,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern FRACTION_COEFFICIENT = Pattern.compile(COEFFICIENT_LETTER, Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_LETTER_CASE = Pattern.compile(LATIN_CASE_CUE, Pattern.CASE_INSENSITIVE);
    private static final Pattern FACTORIAL = Pattern.compile("(?:的)?[阶階]乘|factorial(?![A-Za-z0-9_])",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern FACTORIAL_OPERAND = Pattern.compile("[0-9]+|[A-Za-zΑ-Ωα-ω]");
    private static final Pattern NEGATIVE = Pattern.compile("负|負|negative(?![A-Za-z])|[−-]", Pattern.CASE_INSENSITIVE);
    private static final Pattern RADICAL = Pattern.compile("根[号號](?:[ \\t　]*下的?)?"
        + "|(?:the[ \\t]+)?(square|cube)[ \\t]+root[ \\t]+of(?![A-Za-z])|[√∛]",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern POSTFIX_RADICAL =
        Pattern.compile("(?:[" + POWER_PREFIX + "][ \\t　]*)?(平|立)方根");
    private static final String ENGLISH_TO_THE = "to" + ENGLISH_SPACE + "the" + ENGLISH_SPACE;
    private static final String ENGLISH_POWER_PREFIX = "(?:raised" + ENGLISH_SPACE + ")?" + ENGLISH_TO_THE;
    private static final Pattern MISHEARD_RAISED =
        Pattern.compile("\\brays" + ENGLISH_SPACE + "(?=" + ENGLISH_TO_THE + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEARD_RAISED =
        Pattern.compile("\\braiseds?" + ENGLISH_SPACE + "(?=" + ENGLISH_TO_THE + ")", Pattern.CASE_INSENSITIVE);
    private static final String POWER_LETTER = lowerScriptLetter(POWER_LETTERS);
    private static final String SCRIPT_PAUSE = "(?:[，,][ \\t　]*)?";
    private static final String SCRIPT_PREFIX = SCRIPT_PAUSE + "(?:的[ \\t　]*)?";
    private static final String SCRIPT_PREDICATE = "[ \\t　]*(?:(?:是|[为為])[ \\t　]*)?";
    private static final String SCRIPT_SIGN = "(?:" + NEGATIVE.pattern() + ")[ \\t　]*";
    private static final Pattern SCRIPT_NEGATIVE = Pattern.compile(SCRIPT_SIGN, Pattern.CASE_INSENSITIVE);
    private static final String SCRIPT_NUMBER = INTEGER + "|" + ENGLISH_INTEGER;
    private static final String SIGNED_SCRIPT_NUMBER = "(?:" + SCRIPT_SIGN + ")?(?:" + SCRIPT_NUMBER + ")";
    private static final String UPPER_INDEX_MARKER = "(?:" + SCRIPT_PREFIX + "上[标標]" + SCRIPT_PREDICATE
        + "|" + SCRIPT_PAUSE + "superscript[ \\t]+)";
    private static final Pattern POWER = Pattern.compile("(?:[" + POWER_PREFIX + "][ \\t]*)?(?:平方|立方|([负負−-]?[ \\t]*(?:"
        + INTEGER + "|" + POWER_LETTER + "))"
        + "[ \\t]*次[方幂冪])|squared(?![A-Za-z])|cubed(?![A-Za-z])"
        + "|" + ENGLISH_POWER_PREFIX + "power[ \\t]+of[ \\t]+((?:negative[ \\t]+|[−-][ \\t]*)?(?:" + NUMBER
        + "|" + POWER_LETTER + "))(?![A-Za-z0-9_])"
        + "|" + ENGLISH_POWER_PREFIX + "((?:negative[ \\t]+|[−-][ \\t]*)?(?:" + POWER_ORDINAL
        + "))[ \\t]+power(?![A-Za-z])"
        + "|" + UPPER_INDEX_MARKER
        + "(?<upperIndex>" + SIGNED_SCRIPT_NUMBER + "|" + POWER_LETTER + ")" + LATIN_END
        + "|⁻?(?:[" + SUPERSCRIPTS + "]+|[" + POWER_GLYPHS + "])", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQUARE_SYMBOL = Pattern.compile("平方符[号號]|上[标標][ \\t]*[二2]|superscript[ \\t]+(?:two|2)|squared",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CUBE_SYMBOL = Pattern.compile("立方符[号號]|上[标標][ \\t]*[三3]|superscript[ \\t]+(?:three|3)|cubed",
        Pattern.CASE_INSENSITIVE);
    private static final String INDEX_MARKER = "(?:" + SCRIPT_PREFIX + "下[标標]" + SCRIPT_PREDICATE
        + "|" + SCRIPT_PAUSE + "subscript[ \\t]+)";
    private static final String INDEX_VALUE = "(?:" + SIGNED_SCRIPT_NUMBER + "|" + lowerScriptLetter(INDEX_LETTERS) + ")"
        + LATIN_END;
    private static final Pattern SUBSCRIPT = Pattern.compile(INDEX_MARKER + "(" + INDEX_VALUE + ")",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern SHORT_SUBSCRIPT = Pattern.compile("sub(?:[ \\t]+|(?=[0-9]))(" + SCRIPT_NUMBER + ")" + LATIN_END,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern VARIABLE = Pattern.compile("[A-Za-zΑ-Ωα-ω]");
    private static final Pattern SCRIPT_DECLARATION = Pattern.compile(
        "(?:\\A|(?<=[。！？?!；;\\r\\n])|(?<=\\. ))"
        + "(?<label>[ \\t　]*(?:定[义義]|[设設]|令|(?:define|let)(?=[ \\t])))"
        + "[ \\t　]*(?=" + VARIABLE.pattern() + "[ \\t　]*(?:" + INDEX_MARKER + "|" + UPPER_INDEX_MARKER + "))",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern DECLARATION_BOUNDARY = Pattern.compile(
        NOTE_BOUNDARY.pattern() + "|[.．](?=$|[ \\t　\\r\\n])");
    private static final Pattern WRITTEN_SUBSCRIPT = Pattern.compile("[₊₋]?(?:[" + SUBSCRIPTS + "]+|[" + INDEX_GLYPHS + "])");
    private static final String WORD_START = "(?<![A-Za-z0-9_])";
    private static final String BEFORE_INDEX = "(?=[ \\t　]*" + INDEX_MARKER + "(" + INDEX_VALUE + "))";
    private static final Pattern INDEXED_LETTER = Pattern.compile(WORD_START + "[A-Za-z]" + BEFORE_INDEX,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INDEXED_B_HOMOPHONE = Pattern.compile(WORD_START + "(?:bee|be)" + BEFORE_INDEX,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern SPOKEN_CASE_OR_CAPITAL = Pattern.compile(WORD_START
        + "(?:" + LATIN_CASE_CUE + "[A-Za-z]|((?-i:[A-Z])))" + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern MISHEARD_LOWERCASE = Pattern.compile("\\blowerercase(?=[ \\t]+[A-Za-z]" + LATIN_END + ")",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern SINGLE_LETTER_SCRIPT = Pattern.compile("(?:(?:" + FORMULA_LABEL + ") )?"
        + "(?:[A-Za-z]|[0-9]+(?:\\.[0-9]+)?)"
        + "(?:⁻?[" + POWER_GLYPHS + "]|[" + INDEX_GLYPHS + "])");
    private static final Pattern LETTER_REVIEW = Pattern.compile(
        "(" + ENGLISH_LOWERCASE_CUE + "|" + ENGLISH_UPPERCASE_CUE
        + "|(?:upper|lower)[ \\t]+ca[ \\t]*)([A-Za-z])[ \\t]+subscript[ \\t]+"
        + "([A-Za-z \\t-]{1,30})[。.．]?", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNRESOLVED_INDEX = Pattern.compile(
        "lower(?:er)?[ \\t-]+[A-Za-z \\t-]{1,16}", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLEAR_LATIN_INDEX = Pattern.compile(
        ENGLISH_LOWERCASE_CUE + "[A-Za-z]", Pattern.CASE_INSENSITIVE);
    private static final Pattern RENDERED_LETTER_INDEX = Pattern.compile(
        "[A-Za-z][" + INDEX_GLYPHS + "]");
    private static final String PAUSE = "[,，][ \\t　]*";
    private static final String CHINESE_OPERATOR_JOIN = "[ \\t　]*(?:" + PAUSE + ")?";
    private static final String[] FUNCTION_NAMES = {"sin", "cos", "tan", "arcsin", "arccos", "arctan", "ln", "lg", "abs"};
    private static final Pattern FUNCTION = Pattern.compile(
        "(?:(正弦|sine?)|([余餘]弦|cos(?:ine)?)|(正切|tan(?:gent)?)"
            + "|(反正弦|arc[ \\t]*sine?)|(反[余餘]弦|arc[ \\t]*cos(?:ine)?)|(反正切|arc[ \\t]*tan(?:gent)?)"
            + "|(自然[对對][数數]|natural[ \\t]+log(?:arithm)?|ln)|(常用[对對][数數]|common[ \\t]+log(?:arithm)?|lg)"
            + "|([绝絕][对對]值|absolute[ \\t]+value|abs))" + LATIN_END + "(?:[ \\t]+of\\b)?",
        Pattern.CASE_INSENSITIVE);
    private static final String BRACKET_WORD = CHINESE_OPERATOR_JOIN + "括[号號]";
    private static final Pattern GROUPED_MULTIPLIER_REVIEW = Pattern.compile(
        "(乘(?:" + CHINESE_OPERATOR_JOIN + "以)?|[胜勝剩])" + CHINESE_OPERATOR_JOIN + "(左)?" + BRACKET_WORD);
    private static final String ENGLISH_OPEN = "(?:open(?:ing)?|left)";
    private static final String ENGLISH_CLOSE = "(?:clos(?:e[ds]?|ing)|right)";
    private static final String ENGLISH_BRACKET = "[ \\t]+parenthes(?:is|es)(?![A-Za-z])";
    private static final Pattern OPEN = Pattern.compile("左" + BRACKET_WORD
        + "|[（(]|" + ENGLISH_OPEN + ENGLISH_BRACKET, Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOSE = Pattern.compile("右" + BRACKET_WORD
        + "|[）)]|" + ENGLISH_CLOSE + ENGLISH_BRACKET, Pattern.CASE_INSENSITIVE);
    private static final Pattern ENGLISH_BRACKET_TYPO = Pattern.compile(
        "\\b(?:" + ENGLISH_OPEN + "|" + ENGLISH_CLOSE + ")[ \\t]+(parenthsesis)(?![A-Za-z_])",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern SPOKEN_GROUPED_DIVISION = Pattern.compile(
        "[ \\t]+divided[ \\t]+by[ \\t]*(?:[（(]|" + ENGLISH_OPEN + ENGLISH_BRACKET + ")",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern TWELVE_WITH_SPELLING_TAIL = Pattern.compile("12l(?:ve)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern MISHEARD_N_NAME = Pattern.compile(
        "^(" + LATIN_CASE_CUE + ")and$", Pattern.CASE_INSENSITIVE);
    private static final Pattern MISHEARD_R_NAME = Pattern.compile(
        "(\\b" + LATIN_CASE_CUE + ")(?:or|our)" + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern JOINED_EQUALS_AFTER_CLOSE = Pattern.compile(
        "(" + ENGLISH_CLOSE + ENGLISH_BRACKET + ")[ \\t]*=s" + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern GROUPED_ALGEBRA_DIVISION = Pattern.compile(
        "(?:[0-9]+|[A-Za-z])÷\\(([^=]+)\\)=" + REVIEW_VALUE);
    private static final Pattern SINGLE_TERM_DIVISOR = Pattern.compile("(?:" + REVIEW_VALUE + ")?[A-Za-z]");
    private static final Pattern CASED_LETTER = Pattern.compile(
        "\\b" + LATIN_CASE_CUE + "[A-Za-z]" + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern MISHEARD_CASE_CUE = Pattern.compile(
        "\\b(lower|upper)[ \\t]+k[ \\t]*(?=[A-Za-z]" + LATIN_END + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern REPEATED_CASE_NAME = Pattern.compile(
        "(\\b" + LATIN_CASE_CUE + ")case(?=" + ENGLISH_SPACE + "(?:squared|cubed|to the)\\b)",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern AMBIGUOUS_TWO_COEFFICIENT = Pattern.compile(
        "(\\bequals|^negative)" + ENGLISH_SPACE + "to" + ENGLISH_SPACE
            + "(?=" + LATIN_CASE_CUE + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern CASED_POWER_NOUN = Pattern.compile(
        "(" + CASED_LETTER.pattern() + ENGLISH_SPACE + "(?:square|cube))" + LATIN_END,
        Pattern.CASE_INSENSITIVE);
    private static final Pattern HOMOPHONE_COEFFICIENT = Pattern.compile(
        "(^|\\b" + ENGLISH_OPEN + ENGLISH_BRACKET + ENGLISH_SPACE + ")for(?:[ \\t]+a)?"
            + EXPLICIT_COEFFICIENT_CASE, Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_BRACKET = Pattern.compile("(?:" + PAUSE + ")?括[号號]");
    private static final Pattern CLOSE_HOMOPHONE = Pattern.compile("又" + BRACKET_WORD);
    private static final Pattern GROUPED_MULTIPLY_HOMOPHONE =
        Pattern.compile("[剩胜勝](?=" + CHINESE_OPERATOR_JOIN + "左" + BRACKET_WORD + ")");
    private static final Pattern COMPARISON = Pattern.compile("[=≠≥≤><]");
    private static final Pattern SHORTENED_TEN = Pattern.compile("(?<![.0-9])1(?![.0-9])");
    private static final Pattern PERCENTAGE = Pattern.compile("百分之[ \\t　]*(" + NUMBER + ")|("
        + NUMBER + ")[ \\t　]*[%％]", Pattern.CASE_INSENSITIVE);
    private static final String FRACTION_PARTS = "(" + INTEGER + ")[ \\t　]*分之[ \\t　]*("
        + INTEGER + ")(?![0-9]|" + DECIMAL + ")";
    private static final Pattern CHINESE_FRACTION = Pattern.compile(FRACTION_PARTS);
    private static final String FRACTION_COMPONENT = INTEGER + "|(?:" + LATIN_CASE_CUE + "|"
        + CHINESE_LETTER_LABEL + ")?[A-Za-z]" + LATIN_END;
    private static final Pattern ALGEBRA_FRACTION = Pattern.compile("(" + FRACTION_COMPONENT + ")[ \\t　]*分之[ \\t　]*("
        + FRACTION_COMPONENT + ")(?![0-9]|" + DECIMAL + ")", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNCLEAR_DENOMINATOR = Pattern.compile("几(?=[ \\t　]*分之)");
    private static final Pattern FRACTION_TRAILING_FILLER = Pattern.compile("[ \\t　]*[，,]?[ \\t　]*[嗯哼呃]$");
    private static final Pattern MIXED_FRACTION = Pattern.compile("(" + INTEGER + ")[ \\t　]*又[ \\t　]*"
        + FRACTION_PARTS);
    private static final Pattern PAUSED_MIXED_FRACTION = Pattern.compile("(" + INTEGER + ")"
        + CHINESE_OPERATOR_JOIN + "又" + CHINESE_OPERATOR_JOIN + FRACTION_PARTS);
    private static final Pattern MISHEARD_MIXED_FRACTION = Pattern.compile("(?<![" + NUMBER_CHARS + "])("
        + INTEGER + ")[ \\t　]*[，,、]?[ \\t　]*有" + CHINESE_OPERATOR_JOIN + "(" + FRACTION_PARTS + ")");
    private static final Pattern RUN_TOGETHER_DENOMINATOR = Pattern.compile("(?<![" + NUMBER_CHARS
        + "])([2-9])10(?=[ \\t　]*分之)");
    private static final List<String> DENOMINATORS = Arrays.asList("half", "third", "fourth", "fifth", "sixth",
        "seventh", "eighth", "ninth", "tenth");
    private static final Pattern ENGLISH_FRACTION = Pattern.compile("([0-9]+|zero|" + ENGLISH_BELOW_HUNDRED
        + ")(?:[ \\t]+|[-‐‑])(half|halves|(?:quarter|"
        + String.join("|", DENOMINATORS.subList(1, DENOMINATORS.size())) + ")s?)(?![A-Za-z0-9_])",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern MISHEARD_OPERATOR = Pattern.compile("([胜升剩]" + CHINESE_OPERATOR_JOIN
        + "以)|([乘除])" + CHINESE_OPERATOR_JOIN + "(?:一(?=[ \\t　]*两)|[乙已](?=[ \\t　]*["
        + REVIEW_NUMBER_CHARS + "]))");
    private static final Pattern MISHEARD_TIMES_SEVEN = Pattern.compile(
        "(?:[胜升]" + CHINESE_OPERATOR_JOIN + "[以乙已一]|乘" + CHINESE_OPERATOR_JOIN + "[以乙已])"
        + CHINESE_OPERATOR_JOIN + "[七7气起其](?=[ \\t　]*(?:等[于於]|[=＝]))");
    private static final Pattern MISHEARD_ONE_HUNDRED_MILLION = Pattern.compile("乘(?:"
        + CHINESE_OPERATOR_JOIN + "以)?[ \\t　]*(?:1|一)亿(?![" + REVIEW_NUMBER_CHARS + "])");
    private static final String ENGLISH_OPERATOR_JOIN = "(?:[ \\t]+|[ \\t]*" + PAUSE + ")";
    private static final String OPTIONAL_IS = "(?:is" + ENGLISH_OPERATOR_JOIN + ")?";
    private static final String EQUAL_TO = "equal" + ENGLISH_OPERATOR_JOIN + "to";
    private static final Pattern JOINED_ABSOLUTE_WORD = Pattern.compile(
        WORD_START + "(of|equals?|to)(?=[0-9])", Pattern.CASE_INSENSITIVE);
    private static final Pattern JOINED_ABSOLUTE_OPERATOR = Pattern.compile(
        WORD_START + "(plus|minus|times|by|negative)(?=[0-9])", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAMAGED_ABSOLUTE_NUMBER = Pattern.compile(
        WORD_START + "(?:[0-9]+(?:[a-df-z][a-z]?[0-9]+|e)|(?:" + String.join("|", ENGLISH_TENS)
            + ")[0-9]+[a-z]{0,3})" + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern JOINED_ABSOLUTE_NUMBER = Pattern.compile(
        WORD_START + "(?:[0-9]+[ \\t]+and[0-9]{1,3}|[0-9](?:" + ENGLISH_NONZERO_DIGIT + "))"
            + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern ABSOLUTE_EQUALS_TO = Pattern.compile(
        WORD_START + "equals" + ENGLISH_SPACE + "to" + ENGLISH_SPACE, Pattern.CASE_INSENSITIVE);
    private static final Pattern JOINED_ABSOLUTE_SCALE = Pattern.compile(
        WORD_START + "(hundred|thousand|million|billion)(?=[0-9])", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPOKEN_ABSOLUTE_HUNDREDS = Pattern.compile(
        WORD_START + "(" + ENGLISH_BELOW_HUNDRED + ")" + ENGLISH_SPACE
            + "hundred(?:" + ENGLISH_REMAINDER + "(" + ENGLISH_BELOW_HUNDRED + "|[1-9][0-9]?))?"
            + LATIN_END, Pattern.CASE_INSENSITIVE);
    private static final Pattern ABSOLUTE_REVIEW_SHAPE = Pattern.compile("[#|()−+×÷=]+");
    private static final Pattern ABSOLUTE_SCALE_DIGITS = Pattern.compile("(?<![0-9.])[0-9]{3}");
    private static final Pattern ABSOLUTE_SCALE_WORD =
        Pattern.compile("\\b(?:hundred|thousand|million|billion)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNGROUPED_ABSOLUTE_VALUE = Pattern.compile(
        WORD_START + "(?:the" + ENGLISH_SPACE + ")?absolute" + ENGLISH_SPACE + "value"
            + ENGLISH_SPACE + "of" + ENGLISH_SPACE
            + "((?:(?:" + NEGATIVE.pattern() + ")[ \\t　]*)?(?:" + NUMBER + "))" + LATIN_END
            + "(?=[ \\t　]*(?:$|(?:equals?|" + OPTIONAL_IS + EQUAL_TO + ")" + LATIN_END + "|[=＝]|等[于於]))",
        Pattern.CASE_INSENSITIVE);
    private static final String OR_EQUAL_TO = ENGLISH_OPERATOR_JOIN + "or" + ENGLISH_OPERATOR_JOIN + EQUAL_TO;
    private static final String GREATER_THAN = OPTIONAL_IS + "greater" + ENGLISH_OPERATOR_JOIN + "than";
    private static final String LESS_THAN = OPTIONAL_IS + "less" + ENGLISH_OPERATOR_JOIN + "than";
    private static final String DOES_NOT_EQUAL = "(?:does" + ENGLISH_OPERATOR_JOIN + "not|doesn['’]t)"
        + ENGLISH_OPERATOR_JOIN + "equal";
    private static final Pattern OPERATOR = Pattern.compile("(?:" + PAUSE + ")?(?:"
        + "(加上?|plus(?![A-Za-z])|[+＋])"
        + "|(减去?|減去?|minus(?![A-Za-z])|[-−－])"
        + "|(乘(?:" + CHINESE_OPERATOR_JOIN + "以)?|times(?![A-Za-z])|multiplied"
        + ENGLISH_OPERATOR_JOIN + "by(?![A-Za-z])|[×*])"
        + "|(除" + CHINESE_OPERATOR_JOIN + "以|divided" + ENGLISH_OPERATOR_JOIN + "by(?![A-Za-z])|÷)"
        + "|(不等于|不等於|(?:" + OPTIONAL_IS + "not" + ENGLISH_OPERATOR_JOIN + EQUAL_TO
        + "|" + DOES_NOT_EQUAL + ")(?![A-Za-z])|≠|!=)"
        + "|(大于(?:或)?等于|大於(?:或)?等於|不小于|不小於|" + GREATER_THAN + OR_EQUAL_TO + "(?![A-Za-z])|>=|≥)"
        + "|(小于(?:或)?等于|小於(?:或)?等於|不大于|不大於|" + LESS_THAN + OR_EQUAL_TO + "(?![A-Za-z])|<=|≤)"
        + "|(等于|等於|(?:equals|" + OPTIONAL_IS + EQUAL_TO + "|equal)(?![A-Za-z])|[=＝])"
        + "|(大于|大於|" + GREATER_THAN + "(?![A-Za-z])|>)"
        + "|(小于|小於|" + LESS_THAN + "(?![A-Za-z])|<)"
        + "|((?:约|約|近似)等[于於]|(?:" + OPTIONAL_IS + "approximately" + ENGLISH_OPERATOR_JOIN
        + EQUAL_TO + "|approximately" + ENGLISH_OPERATOR_JOIN + "equals)(?![A-Za-z])|≈))"
        + "(?:[ \\t　]*" + PAUSE + ")?", Pattern.CASE_INSENSITIVE);
    private static final String OPERATORS = "+−×÷≠≥≤=><≈";
    private static final String GROUP_SUFFIXES = "和差积積商";
    private static final String GROUP_OPERATORS = "+−××÷";
    private static final Pattern GROUP_SUFFIX = Pattern.compile("[的之]([" + GROUP_SUFFIXES + "])");
    private static final Pattern FRACTION_BAR = Pattern.compile("(?:" + PAUSE + ")?分" + CHINESE_OPERATOR_JOIN
        + "之" + CHINESE_OPERATOR_JOIN);
    private static final String FRACTION_OPERAND = "[" + REVIEW_NUMBER_CHARS + "]+";
    private static final Pattern FRACTION_PLACE_VALUE = Pattern.compile(
        "(?<![" + REVIEW_NUMBER_CHARS + "])(?:" + POSSIBLE_HUNDREDS + FRACTION_BAR.pattern() + FRACTION_OPERAND
        + "|" + FRACTION_OPERAND + FRACTION_BAR.pattern() + POSSIBLE_HUNDREDS
        + ")(?![" + REVIEW_NUMBER_CHARS + "])");
    private static final String DENOMINATOR_BOUNDARY = "(?<![" + REVIEW_NUMBER_CHARS + "])";
    private static final Pattern MERGED_TEEN_DENOMINATOR =
        Pattern.compile(DENOMINATOR_BOUNDARY + "10[1-9]" + FRACTION_BAR.pattern());
    private static final Pattern SPOKEN_TEEN_DENOMINATOR =
        Pattern.compile(DENOMINATOR_BOUNDARY + "(十[一二三四五六七八九])" + FRACTION_BAR.pattern());
    private static final Pattern FRACTION_LETTER_PAUSE = Pattern.compile("(" + FRACTION_BAR.pattern() + INTEGER
        + ")[ \\t　]*[，,][ \\t　]*(?=[小大][写寫]" + LETTER_LABEL + "[A-Za-z]" + LATIN_END + ")");
    private static final Pattern MANDARIN_CASED_VARIABLE =
        Pattern.compile("([小大][写寫]" + LETTER_LABEL + ")([A-Za-z]|\\p{IsHan})" + LATIN_END);
    private static final Pattern WHOLE_DIVISION = Pattern.compile("(?:" + PAUSE + ")?整[体體]除"
        + CHINESE_OPERATOR_JOIN + "以");
    private static final Pattern NEXT_OPERATION = Pattern.compile("(?:" + PAUSE + ")?再" + CHINESE_OPERATOR_JOIN);
    private static final Pattern GROUP_LINK = Pattern.compile("[与與和]");
    private static final Pattern ARITHMETIC = Pattern.compile("[+−×÷=≠≥≤><]");
    private static final Pattern NUMERIC_VALUE = Pattern.compile("[0-9]+(?:\\.[0-9]+|/[0-9]+)?%?");
    private static final Pattern EXACT_DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");
    private static final Pattern ABSOLUTE_NUMBER = Pattern.compile("\\|−?(" + EXACT_DECIMAL.pattern() + ")\\|");
    private static final Pattern MEASURED_RESULT_VALUE = Pattern.compile(REVIEW_VALUE);
    private static final Pattern JOINED_LENGTH_UNIT_POWER =
        Pattern.compile("\\b((?i:square|cubic))(km|cm|dm|mm|[μµ]m|nm|m)$");
    private static final Pattern DAMAGED_KILOMETERS_PER_HOUR =
        Pattern.compile("(?i)\\bkilomet(?:er|re)s?(?:mph|m?\\h+perph|m\\h+per\\h+hours?)$");
    private static final Pattern NUMBER_RECHECK = Pattern.compile("[0-9]+[./%]|[0-9]{3,}");
    private static final Pattern EQUATION_NUMBER_PAUSE = Pattern.compile(
        "(?:(?<=[0-9])[，,][ \\t　]*(?=[0-9])|(?<=分)[，,][ \\t　]*(?=之))");
    private static final Pattern NORMALIZATION_CUE = Pattern.compile("[0-9]+[./%]|[0-9]{4,}");
    private static final Pattern LARGE_FRACTION = Pattern.compile("[0-9]+/[1-9][0-9]{2,}");
    private static final Pattern WHOLE_OR_PERCENT = Pattern.compile("[0-9]+%?");
    private static final Pattern LONG_VALUE = Pattern.compile("([0-9]+)(\\.[0-9]+)?");

    private final String expression;
    private final boolean inferBrackets;
    private final boolean reviewAlgebraFractions;
    private int at;
    private boolean hasMath;
    private boolean hasPostfixRadical;
    private boolean spokenGreek;
    private boolean hasVariable;
    private boolean hasAlgebraFraction;
    private boolean hasUnits;
    private boolean hasFunction;

    private static Map<String, String> mandarinLetterNames() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("杰", "J");
        names.put("傑", "J");
        names.put("节", "J");
        names.put("節", "J");
        names.put("欧", "O");
        names.put("歐", "O");
        names.put("优", "U");
        names.put("優", "U");
        names.put("达不溜", "W");
        names.put("達不溜", "W");
        names.put("艾克斯", "X");
        names.put("歪", "Y");
        return names;
    }

    private static Map<String, String> englishLetterNames() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("ar", "R");
        names.put("are", "R");
        names.put("aitch", "H");
        names.put("bee", "B");
        names.put("cue", "Q");
        names.put("dee", "D");
        names.put("double u", "W");
        names.put("double you", "W");
        names.put("el", "L");
        names.put("em", "M");
        names.put("en", "N");
        names.put("ess", "S");
        names.put("ex", "X");
        names.put("eye", "I");
        names.put("jay", "J");
        names.put("kay", "K");
        names.put("oh", "O");
        names.put("queue", "Q");
        names.put("see", "C");
        names.put("tee", "T");
        names.put("vee", "V");
        names.put("why", "Y");
        names.put("you", "U");
        names.put("zed", "Z");
        names.put("zee", "Z");
        return names;
    }

    private static Map<String, Character> greekNames() {
        Map<String, Character> names = new LinkedHashMap<>();
        addGreek(names, 'α', "alpha", "阿尔法", "阿爾法");
        addGreek(names, 'β', "beta", "贝塔", "貝塔");
        addGreek(names, 'γ', "gamma", "伽马", "伽馬");
        addGreek(names, 'δ', "delta", "德尔塔", "德爾塔");
        addGreek(names, 'ε', "epsilon", "艾普西龙", "艾普西龍");
        addGreek(names, 'ζ', "zeta");
        addGreek(names, 'η', "eta");
        addGreek(names, 'θ', "theta", "西塔");
        addGreek(names, 'ι', "iota");
        addGreek(names, 'κ', "kappa");
        addGreek(names, 'λ', "lambda", "拉姆达", "拉姆達");
        addGreek(names, 'μ', "mu");
        addGreek(names, 'ν', "nu");
        addGreek(names, 'ξ', "xi");
        addGreek(names, 'ο', "omicron");
        addGreek(names, 'π', "pi", "圆周率", "圓周率");
        addGreek(names, 'ρ', "rho");
        addGreek(names, 'σ', "sigma", "西格玛", "西格瑪");
        addGreek(names, 'τ', "tau");
        addGreek(names, 'υ', "upsilon");
        addGreek(names, 'φ', "phi");
        addGreek(names, 'χ', "chi");
        addGreek(names, 'ψ', "psi");
        addGreek(names, 'ω', "omega", "欧米伽", "歐米伽");
        return names;
    }

    private static void addGreek(Map<String, Character> names, char letter, String... readings) {
        for (String reading : readings) names.put(reading, letter);
    }

    private SpokenFormula(String expression) {
        this(expression, false);
    }

    private SpokenFormula(String expression, boolean inferBrackets) {
        this(expression, inferBrackets, false);
    }

    private SpokenFormula(String expression, boolean inferBrackets, boolean reviewAlgebraFractions) {
        this.expression = expression;
        this.inferBrackets = inferBrackets;
        this.reviewAlgebraFractions = reviewAlgebraFractions;
    }

    static String format(String text) {
        String whole = formatExpression(text);
        if (!whole.equals(text)) return whole;
        // A complete formula explicitly labeled inside a note can retain its surrounding prose.
        Matcher labels = HEADING.matcher(text);
        Matcher boundary = NOTE_BOUNDARY.matcher(text);
        StringBuilder rendered = null;
        int copied = 0;
        while (labels.find()) {
            int start = labels.start();
            int end = noteEnd(text, boundary, labels.end());
            String original = text.substring(start, end);
            String formula = formatExpression(original);
            if (formula.equals(original)) {
                int bodyStart = afterHeadingPause(text, labels.end());
                if (bodyStart >= end) continue;
                int joined = equationEnd(text, bodyStart, end);
                if (joined == end) continue;
                String body = text.substring(bodyStart, joined).trim();
                String expression = formatExpression(body);
                // Require a complete explicit equation before inserting punctuation into a joined note.
                if (expression.equals(body) || expression.indexOf('=') < 0) continue;
                end = joined;
                formula = labels.group() + " " + expression + inferredComma(text, joined);
            }
            if (rendered == null) rendered = new StringBuilder(text.length());
            rendered.append(text, copied, start).append(formula);
            copied = end;
        }
        String note = rendered == null ? text : rendered.append(text, copied, text.length()).toString();
        return formatScriptDeclarations(note);
    }

    private static String formatScriptDeclarations(String text) {
        Matcher declaration = SCRIPT_DECLARATION.matcher(text);
        Matcher boundary = DECLARATION_BOUNDARY.matcher(text);
        StringBuilder rendered = null;
        int copied = 0;
        while (declaration.find()) {
            int start = declaration.end();
            int end = noteEnd(text, boundary, start);
            String body = text.substring(start, end);
            String formula = formatExpression(body);
            if (formula.equals(body)) continue;
            if (rendered == null) rendered = new StringBuilder(text.length());
            rendered.append(text, copied, declaration.start()).append(declaration.group("label"))
                .append(' ').append(formula);
            copied = end;
        }
        return rendered == null ? text : rendered.append(text, copied, text.length()).toString();
    }

    private static int afterHeadingPause(String text, int labelEnd) {
        Matcher pause = FORMULA_PAUSE.matcher(text).region(labelEnd, text.length());
        return pause.lookingAt() ? pause.end() : labelEnd;
    }

    private static int noteEnd(String text, Matcher boundary, int start) {
        boundary.region(start, text.length());
        int end = boundary.find() ? boundary.start() : text.length();
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        return end;
    }

    private static int followupStart(String text, int start, int end) {
        Matcher followup = JOINED_FOLLOWUP.matcher(text).region(start, end);
        return followup.find() ? followup.start() : end;
    }

    private static int equationEnd(String text, int start, int end) {
        int followup = followupStart(text, start, end);
        Matcher pauses = PROSE_PAUSE.matcher(text).region(start, followup);
        Matcher continuation = OPERATOR.matcher(text);
        while (pauses.find() && pauses.start() - start <= 160) {
            int comma = pauses.start();
            if (continuation.region(comma, end).lookingAt()) continue;
            String body = text.substring(start, comma).trim();
            if (checkedReading(body, Equality.TRUE) != null || interruptedMultiplication(body) != null) return comma;
            Matcher uncertain = MISHEARD_OPERATOR.matcher(body);
            if (!uncertain.find()) continue;
            VoicePhraseHints.Change change = operatorCorrection(uncertain);
            String reading = body.substring(0, change.start) + change.spelling + body.substring(change.end);
            if (!uncertain.find() && checkedReading(reading, Equality.TRUE) != null) return comma;
        }
        return followup;
    }

    // A prose clause may begin before a later instruction such as “最后一列”.
    // Use this boundary only for suggestions the user can confirm.
    private static int inferredNoteStart(String text, int start, int end) {
        int limit = Math.min(end, start + 160);
        Matcher equals = SPELLED_EQUALITY.matcher(text).region(start, limit);
        if (!equals.find()) return end;
        int rhs = equals.end();
        SpokenFormula result = new SpokenFormula(text.substring(rhs, limit));
        if (result.operand() == null) return end;
        int suffix = rhs + result.at;
        Matcher pause = PROSE_PAUSE.matcher(text).region(suffix, end);
        int prose = pause.lookingAt() ? pause.end() : suffix;
        if (prose >= limit || QUANTITY_SUFFIX.matcher(text).region(prose, end).lookingAt()
            || QUANTITY_RANGE.matcher(text).region(prose, end).lookingAt()) return end;

        Matcher operator = OPERATOR.matcher(text).region(prose, end);
        if (operator.lookingAt()) {
            // A single syllable may start a noun such as 加号 or 乘车证.
            if (operator.end() != prose + 1 || !PLACED_NOTE.matcher(text).region(prose, end).lookingAt()) return end;
            int argument = operator.end();
            if (SYMBOLIC_OPERAND.matcher(text).region(argument, end).lookingAt()
                || new SpokenFormula(text.substring(argument, limit)).operand() != null) return end;
        }
        return JOINED_PROSE.matcher(text).region(prose, end).lookingAt() ? suffix : end;
    }

    private static String inferredComma(String text, int start) {
        return "，,".indexOf(text.charAt(start)) < 0 ? "，" : "";
    }

    private static String formatExpression(String text) {
        return formatExpression(text, false);
    }

    private static String formatExpression(String text, boolean inferGrouping) {
        // Standalone measurements, paths and incomplete formulas stay in prose.
        if (text.isEmpty() || text.length() > 160) return text;
        Matcher heading = HEADING.matcher(text);
        String label = heading.lookingAt() ? heading.group() + " " : "";
        int start = label.isEmpty() ? 0 : afterHeadingPause(text, heading.end());
        int end = text.length();
        if ("。.．".indexOf(text.charAt(end - 1)) >= 0) end--;
        if (end <= start) return text;
        String input = text.substring(start, end);
        if (!SPOKEN.matcher(input).find()) return text;
        if (label.isEmpty() && !inferGrouping) {
            if (SQUARE_SYMBOL.matcher(input).matches()) return "²";
            if (CUBE_SYMBOL.matcher(input).matches()) return "³";
            Matcher subscript = SUBSCRIPT.matcher(input);
            if (subscript.matches()) {
                String rendered = renderIndex(subscript.group(1));
                if (rendered != null) return rendered;
            }
            Matcher power = POWER.matcher(input);
            if (power.matches() && (POWER_PREFIX.indexOf(input.charAt(0)) >= 0 || power.group("upperIndex") != null)) {
                String exponent = exponent(power);
                if (exponent != null) return exponent;
            }
        }
        // In English formulas the recognizer may transcribe a thousands separator as a comma.
        if (input.indexOf(',') >= 0 && ENGLISH_MATH_WORD.matcher(input).find()) {
            input = ENGLISH_GROUPED_INTEGER.matcher(input).replaceAll(match -> match.group().replace(",", ""));
        }
        SpokenFormula parser = new SpokenFormula(input);
        String rendered = parser.parse(true, inferGrouping ? Grouping.CHECKED : Grouping.EXPLICIT);
        if (rendered != null && parser.at == input.length()
                && (parser.hasMath || parser.hasUnits && !label.isEmpty())) {
            if (parser.spokenGreek && label.isEmpty() && !parser.hasFunction
                    && !GREEK_FORMULA_CUE.matcher(rendered).find()) return text;
            return label + rendered;
        }
        String shortEquality = englishShortEquality(input);
        return shortEquality == null ? text : label + shortEquality;
    }

    private static String englishShortEquality(String input) {
        Matcher shorthand = ENGLISH_SHORT_EQUALITY.matcher(input);
        if (!shorthand.find()) return null;
        String explicit = shorthand.replaceFirst(" equals ");
        SpokenFormula parser = new SpokenFormula(explicit);
        String rendered = parser.parse(true, Grouping.EXPLICIT);
        if (rendered == null || parser.at != explicit.length()) return null;
        Matcher equality = REVIEW_EQUALITY.matcher(rendered);
        return equality.matches() && (equality.group(2) != null || equality.group(3) != null) ? rendered : null;
    }

    static boolean canRecheckSpokenLetters(String raw) {
        return unresolvedLetterIndex(raw.trim()) != null || reviewAlgebraCoefficient(raw) != null
            || reviewAlgebraDivision(raw) != null || reviewAlgebraCase(raw) != null;
    }

    static VoicePhraseHints.Change recheckedSpokenLetters(String raw, String formatted, String spoken) {
        String coefficient = reviewAlgebraCoefficient(raw);
        if (coefficient != null) {
            String hearing = HOMOPHONE_COEFFICIENT.matcher(spoken.trim()).replaceAll("$1four ");
            return confirmAlgebra(formatted, coefficient, hearing);
        }
        String division = reviewAlgebraDivision(raw);
        if (division != null) return confirmAlgebraDivision(formatted, division, spoken);
        String caseReading = reviewAlgebraCase(raw);
        if (caseReading != null) {
            return caseReading.equals(casedAlgebraReading(spoken)) && !caseReading.equals(formatted)
                ? new VoicePhraseHints.Change(0, formatted.length(), formatted, caseReading) : null;
        }
        Matcher original = unresolvedLetterIndex(raw.trim());
        if (original == null) return null;
        String reading = spoken.trim();
        Matcher alternate = LETTER_REVIEW.matcher(reading);
        String rendered = formatExpression(reading);
        if (!alternate.matches() || !RENDERED_LETTER_INDEX.matcher(rendered).matches()
                || reviewBase(original) != rendered.charAt(0)) return null;
        return new VoicePhraseHints.Change(0, formatted.length(), formatted, rendered);
    }

    private static Matcher unresolvedLetterIndex(String raw) {
        Matcher source = LETTER_REVIEW.matcher(raw);
        // Restrict rehearing to a damaged English lowercase cue. Mandarin letter names
        // can leave both recognizers agreeing on the wrong base even when the case is explicit.
        if (!source.matches()) return null;
        String tail = source.group(3).trim();
        return UNRESOLVED_INDEX.matcher(tail).matches() && !CLEAR_LATIN_INDEX.matcher(tail).matches()
            && formatExpression(raw).equals(raw) ? source : null;
    }

    private static char reviewBase(Matcher source) {
        char base = source.group(2).charAt(0);
        boolean lower = source.group(1).regionMatches(true, 0, "lower", 0, 5);
        return lower ? Character.toLowerCase(base) : Character.toUpperCase(base);
    }

    static boolean canRecheckNumber(String raw, String formatted) {
        if (absoluteEquationForNumberReview(raw, formatted) != null) return true;
        if (reviewAlgebraCoefficient(raw) != null || reviewAlgebraDivision(raw) != null) return true;
        if (englishPowerReview(raw, formatted) != null || englishNumberReview(raw, formatted) != null) return true;
        if (unclearDenominatorTemplate(raw) != null) return true;
        // The Mandarin place-value fallback is broad. English formulas use only the
        // narrower check above, so already formatted numbers do not trigger a second decode.
        Matcher english = ENGLISH_MATH_WORD.matcher(raw);
        if (english.find()) {
            ExpressionSpan source = numberReviewSpan(raw, HEADING.matcher(raw).find());
            if (source != null && english.region(source.start, source.end).find()) return false;
        }
        if (reviewSpokenNumber(raw, formatted) != null || reviewOneOrTen(formatted) != null) return true;
        String original = raw.trim();
        if (!formatted.equals(original) && formatted.equals(formatExpression(original))
                && NUMBER_RECHECK.matcher(formatted).find() && ARITHMETIC.matcher(formatted).find()) return true;
        GroupedMultiplication grouped = groupedMultiplication(raw);
        return grouped != null && grouped.needsNumberReview() || reviewNumericEquation(raw, formatted) != null
            || compoundFormula(formatted, true) != null || boundaryNumberReview(formatted) != null;
    }

    static boolean canRecheckMultiplier(String raw, String formatted) {
        NumberReview review = reviewSpokenNumber(raw, formatted);
        return review != null && review.multiplier;
    }

    /** Compares two readings of one utterance and proposes the span containing changed operands. */
    static VoicePhraseHints.Change recheckedNumber(String raw, String formatted, String spoken) {
        String original = spoken.trim();
        String absolute = absoluteEquationForNumberReview(raw, formatted);
        if (absolute != null) {
            if (!spellsAbsoluteScale(original) || !absolute.equals(parsedAbsoluteEquation(original))) return null;
            return new VoicePhraseHints.Change(0, formatted.length(), formatted, absolute);
        }
        String algebra = reviewAlgebraCoefficient(raw);
        if (algebra != null) return confirmAlgebra(formatted, algebra, original);
        String division = reviewAlgebraDivision(raw);
        if (division != null) return confirmAlgebraDivision(formatted, division, original);
        EnglishPowerReview power = englishPowerReview(raw, formatted);
        if (power != null) return power.confirm(formatted, original);
        EnglishNumberReview english = englishNumberReview(raw, formatted);
        if (english != null) return english.confirm(formatted, original);
        String fractionTemplate = unclearDenominatorTemplate(raw);
        if (fractionTemplate != null) return confirmFractionDenominator(formatted, original, fractionTemplate);
        NumberReview number = reviewSpokenNumber(raw, formatted);
        if (number != null) {
            ExpressionSpan span = numberReviewSpan(original, number.labeled);
            if (span == null) return null;
            String hearing = span.in(original);
            String heard = formatExpression(hearing);
            if (heard.equals(hearing)) {
                String groupedReading = formatExpression(hearing.trim(), true);
                if (consistentArithmetic(groupedReading)) heard = groupedReading;
            }
            if (number.multiplier && heard.equals(hearing)) {
                VoicePhraseHints.Change operator = suggestMisheardOperator(original);
                if (operator != null) {
                    String corrected = original.substring(0, operator.start) + operator.spelling
                        + original.substring(operator.end);
                    ExpressionSpan correctedSpan = numberReviewSpan(corrected, number.labeled);
                    if (correctedSpan != null) heard = formatExpression(correctedSpan.in(corrected));
                }
            }
            return number.confirm(formatted, heard);
        }
        GroupedMultiplication grouped = groupedMultiplication(raw);
        if (grouped != null && grouped.needsNumberReview()) {
            String reheard = grouped.confirm(original);
            return reheard == null ? null : new VoicePhraseHints.Change(0, formatted.length(), formatted, reheard);
        }
        VoicePhraseHints.Change ten = reviewOneOrTen(formatted);
        if (ten != null) {
            ExpressionSpan primary = singleLabeledExpression(formatted);
            String alternate = format(original);
            ExpressionSpan reheard = singleLabeledExpression(alternate);
            if (reheard != null && primary.replacing(formatted, ten).equals(reheard.in(alternate))) return ten;
        }
        NumericEquationReview equation = reviewNumericEquation(raw, formatted);
        if (equation != null) return equation.confirm(formatted, original);
        VoicePhraseHints.Change compound = compoundFormula(formatted, true);
        if (compound != null) return confirmCompoundNumbers(compound, original);
        VoicePhraseHints.Change boundary = boundaryNumberReview(formatted);
        if (boundary != null) return confirmBoundaryNumbers(boundary, original);
        String heard = formatExpression(original);
        if (heard.equals(original)) return null;
        Matcher given = NUMERIC_VALUE.matcher(formatted);
        Matcher reheard = NUMERIC_VALUE.matcher(heard);
        int changedStart = -1;
        int changedEnd = 0;
        int heardStart = 0;
        int heardChangedEnd = 0;
        // Short integer readings can be missing place values. Require digits to match
        // before suggesting a fraction when there was no stronger normalization cue.
        boolean requireDigitEvidence = !NORMALIZATION_CUE.matcher(formatted).find();
        boolean allChangesHaveDigitEvidence = true;
        int end = 0;
        int heardEnd = 0;
        while (given.find()) {
            if (!reheard.find() || !formatted.substring(end, given.start()).equals(heard.substring(heardEnd, reheard.start()))) {
                return null;
            }
            String before = given.group();
            String after = reheard.group();
            if (!before.equals(after)) {
                if (!worthReviewingNumber(before, after)) return null;
                allChangesHaveDigitEvidence &= !LARGE_FRACTION.matcher(after).matches()
                    || looksLikeFlattenedFraction(before, after);
                if (!allChangesHaveDigitEvidence && (requireDigitEvidence || changedStart >= 0)) return null;
                if (changedStart < 0) {
                    changedStart = given.start();
                    heardStart = reheard.start();
                }
                changedEnd = given.end();
                heardChangedEnd = reheard.end();
            }
            end = given.end();
            heardEnd = reheard.end();
        }
        if (changedStart < 0 || reheard.find() || !formatted.substring(end).equals(heard.substring(heardEnd))) return null;
        return new VoicePhraseHints.Change(changedStart, changedEnd, formatted.substring(changedStart, changedEnd),
            heard.substring(heardStart, heardChangedEnd));
    }

    private static NumericEquationReview reviewNumericEquation(String raw, String formatted) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        boolean labeled = HEADING.matcher(raw).find();
        ExpressionSpan input = numberReviewSpan(raw, labeled);
        ExpressionSpan target = numberReviewSpan(formatted, labeled);
        if (input == null || target == null || input.needsBoundaryConfirmation || target.needsBoundaryConfirmation)
            return null;
        // A recognizer can insert a comma within a numeral or within 分之.
        String body = EQUATION_NUMBER_PAUSE.matcher(input.in(raw)).replaceAll("");
        Matcher equality = SPELLED_EQUALITY.matcher(body);
        if (!equality.find() || !equality.find() && !INSERTED_ONE.matcher(body).find()
                && !MERGED_TEEN_DENOMINATOR.matcher(body).find()) return null;
        List<List<String>> sides = numericEqualitySides(body);
        return sides.isEmpty() || consistentArithmetic(reviewEquation(body))
            ? null : new NumericEquationReview(target, labeled, sides);
    }

    private static List<List<String>> numericEqualitySides(String text) {
        String body = withoutFinalPeriod(text.trim());
        if (body.length() > 160) return List.of();
        List<String> tokens = CompoundFormula.tokenize(body);
        if (tokens == null || tokens.stream().noneMatch(token -> token.length() == 1 && "+−×÷/".contains(token)))
            return List.of();
        List<List<String>> sides = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= tokens.size(); i++) {
            if (i < tokens.size() && !tokens.get(i).equals("=")) continue;
            sides.add(tokens.subList(start, i));
            start = i + 1;
        }
        return sides.size() >= 2 && sides.size() <= 8 ? sides : List.of();
    }

    /** A chain needs two unchanged sides. A two-sided equation needs corroborated Mandarin tens. */
    private static final class NumericEquationReview {
        final ExpressionSpan target;
        final boolean labeled;
        final List<List<String>> sides;

        NumericEquationReview(ExpressionSpan target, boolean labeled, List<List<String>> sides) {
            this.target = target;
            this.labeled = labeled;
            this.sides = sides;
        }

        VoicePhraseHints.Change confirm(String formatted, String spoken) {
            if (LITERAL_NOTE.matcher(spoken).find()) return null;
            ExpressionSpan alternate = numberReviewSpan(spoken, labeled);
            if (alternate == null || alternate.needsBoundaryConfirmation) return null;
            String body = alternate.in(spoken);
            List<List<String>> heard = numericEqualitySides(body);
            if (heard.size() != sides.size()) return null;
            boolean single = sides.size() == 2;
            LinkedHashSet<List<String>> unchanged = new LinkedHashSet<>();
            int changed = 0;
            for (int i = 0; i < sides.size(); i++) {
                List<String> before = sides.get(i);
                List<String> after = heard.get(i);
                if (before.equals(after)) unchanged.add(before);
                else if (++changed > 2 || !oneChangedOperand(before, after, body, single)
                        && !(single && repeatedTeenDenominator(before, after, heard, body))) return null;
            }
            if (changed == 0 || unchanged.size() < (single ? 1 : 2)) return null;
            String reading = withoutFinalPeriod(body.trim());
            String rendered = reviewEquation(body);
            // Matching values cannot distinguish where a named operand starts.
            if (GROUP_SUFFIX.matcher(reading).find() || !consistentArithmetic(rendered)) {
                rendered = CompoundFormula.read(reading, hasExplicitFractionScope(reading));
            }
            return rendered == null || !consistentArithmetic(rendered)
                ? null : target.replacement(formatted, rendered, labeled);
        }

        private static boolean oneChangedOperand(List<String> before, List<String> after, String spoken,
                                                  boolean confirmTens) {
            if (before.size() != after.size()) return false;
            boolean changed = false;
            for (int i = 0; i < before.size(); i++) {
                String left = before.get(i);
                String right = after.get(i);
                if (left.equals(right)) continue;
                if (changed || !EXACT_DECIMAL.matcher(left).matches() || !EXACT_DECIMAL.matcher(right).matches())
                    return false;
                if (confirmTens && !confirmsSpokenTens(left, right, spoken)) return false;
                changed = true;
            }
            return changed;
        }

        private static boolean confirmsSpokenTens(String before, String after, String spoken) {
            if (!INSERTED_ONE.matcher(before).matches()
                    || !after.equals(before.substring(0, 1) + before.substring(2))) return false;
            Matcher tens = SPOKEN_TENS.matcher(spoken);
            while (tens.find()) {
                if (number(tens.group()).equals(after)) return true;
            }
            return false;
        }

        private static boolean repeatedTeenDenominator(List<String> before, List<String> after,
                                                       List<List<String>> heardSides, String spoken) {
            if (before.size() != after.size()) return false;
            String denominator = "";
            int changes = 0;
            for (int i = 0; i < before.size(); i++) {
                String merged = before.get(i);
                String heard = after.get(i);
                if (merged.equals(heard)) continue;
                if (i + 1 == after.size() || !after.get(i + 1).equals("/") || heard.length() != 2
                        || heard.charAt(0) != '1' || heard.charAt(1) < '1' || heard.charAt(1) > '9'
                        || !merged.equals("10" + heard.charAt(1)) || ++changes > 3) return false;
                if (!denominator.isEmpty() && !denominator.equals(heard)) return false;
                denominator = heard;
            }
            if (changes < 2) return false;
            // Count the written-out denominators as well as the matching values in the token stream.
            // A digit-only reread cannot identify which occurrence was spoken as a teen.
            int occurrences = 0;
            for (List<String> side : heardSides) {
                for (int i = 0; i + 1 < side.size(); i++) {
                    if (side.get(i).equals(denominator) && side.get(i + 1).equals("/")) occurrences++;
                }
            }
            int spelled = 0;
            Matcher teens = SPOKEN_TEEN_DENOMINATOR.matcher(spoken);
            while (teens.find()) {
                if (denominator.equals(number(teens.group(1)))) spelled++;
            }
            return spelled == occurrences;
        }
    }

    /** Check whether both readings express the same complete numeric power equation. */
    private static EnglishPowerReview englishPowerReview(String raw, String formatted) {
        if (!MISHEARD_RAISED.matcher(raw).find() || LITERAL_NOTE.matcher(raw).find()) return null;
        boolean labeled = HEADING.matcher(raw).find();
        ExpressionSpan source = numberReviewSpan(raw, labeled);
        if (source == null || source.needsBoundaryConfirmation) return null;
        String equation = powerReading(source.in(raw), MISHEARD_RAISED, true);
        if (!POWER_EQUALITY.matcher(equation).matches()) return null;
        ExpressionSpan target = numberReviewSpan(formatted, labeled);
        if (target == null || target.needsBoundaryConfirmation
                || !equation.equals(powerReading(target.in(formatted), MISHEARD_RAISED, true))) return null;
        return new EnglishPowerReview(target, equation, labeled);
    }

    private static String powerReading(String text, Pattern spelling, boolean recoverOrdinal) {
        Matcher verb = spelling.matcher(text);
        if (!verb.find()) return "";
        String reading = verb.replaceFirst("raised ");
        Matcher ordinal = BARE_RESULT_ORDINAL.matcher(reading);
        if (recoverOrdinal && ordinal.find()) {
            String equation = checkedOrdinalReading(reading, ordinal);
            return equation == null ? "" : equation;
        }
        return reviewEquation(reading);
    }

    private static final class EnglishPowerReview {
        final ExpressionSpan target;
        final String equation;
        final boolean labeled;

        EnglishPowerReview(ExpressionSpan target, String equation, boolean labeled) {
            this.target = target;
            this.equation = equation;
            this.labeled = labeled;
        }

        VoicePhraseHints.Change confirm(String formatted, String spoken) {
            if (LITERAL_NOTE.matcher(spoken).find()) return null;
            boolean heardLabel = labeled && HEADING.matcher(spoken).find();
            ExpressionSpan alternate = numberReviewSpan(spoken, heardLabel);
            if (alternate == null || alternate.needsBoundaryConfirmation
                    || !equation.equals(powerReading(alternate.in(spoken), HEARD_RAISED, false))) return null;
            return target.replacement(formatted, equation, labeled);
        }
    }

    static boolean canRecheckEnglishResult(String raw, String formatted) {
        var review = englishNumberReview(raw, formatted);
        return review != null && review.ambiguousResult;
    }

    /** Review a possible misheard number only within one complete equality. */
    private static EnglishNumberReview englishNumberReview(String raw, String formatted) {
        if (LITERAL_NOTE.matcher(raw).find()) return null;
        boolean labeled = HEADING.matcher(raw).find();
        ExpressionSpan source = numberReviewSpan(raw, labeled);
        if (source == null || source.needsBoundaryConfirmation) return null;
        String body = source.in(raw);
        Matcher ordinal = BARE_RESULT_ORDINAL.matcher(body);
        boolean scale = ENGLISH_SCALE.matcher(body).find();
        boolean bareLetter = BARE_H_RESULT.matcher(body).find();
        boolean bareOrdinal = ordinal.find();
        String recovered = recoverEnglishOperand(body);
        if (!scale && !bareLetter && !bareOrdinal && recovered == null) return null;
        ExpressionSpan target = numberReviewSpan(formatted, labeled);
        if (target == null || target.needsBoundaryConfirmation) return null;
        String before = reviewEquation(target.in(formatted));
        String proposed = null;
        if (recovered != null) {
            if (!before.equals(withoutFinalPeriod(body))) return null;
            proposed = checkedReading(recovered, Equality.TRUE);
            if (proposed == null) return null;
        } else if (bareLetter) {
            Matcher equation = LETTER_EQUALITY.matcher(before);
            if (!equation.matches() || (equation.group(2) == null && equation.group(3) == null)) return null;
            // The recognizer can emit H where a second reading hears eight.
            // Only offer that reading if the other side of the equality supports it.
            proposed = before.substring(0, before.length() - 1) + "8";
            if (checkEquality(proposed) != Equality.TRUE) return null;
        } else if (bareOrdinal && before.equals(withoutFinalPeriod(body))) {
            proposed = checkedOrdinalReading(body, ordinal);
            if (proposed == null) return null;
        } else if (!scale || checkEquality(before) != Equality.FALSE) {
            return null;
        }
        return new EnglishNumberReview(target, labeled, before, proposed, proposed != null && (bareLetter || bareOrdinal));
    }

    private static String recoverEnglishOperand(String body) {
        Matcher joined = JOINED_ENGLISH_OPERATOR.matcher(body);
        if (joined.find()) return body.substring(0, joined.end()) + " " + body.substring(joined.end());
        String recovered = recoverPartialEnglishNumber(body, MIXED_DIGIT_WORD);
        if (recovered != null) return recovered;
        Matcher extra = EXTRA_OPERAND_L.matcher(body);
        return extra.find() ? extra.group(1) + body.substring(extra.end()) : null;
    }

    private static String recoverPartialEnglishNumber(String body, Pattern pattern) {
        Matcher partial = pattern.matcher(body);
        if (partial.find()) {
            int digit = partial.group(1).charAt(0) - '0';
            if (ENGLISH_NUMBERS.get(digit).substring(1).equalsIgnoreCase(partial.group(2))) {
                return digit + body.substring(partial.end());
            }
        }
        return null;
    }

    private static String reviewAlgebraCoefficient(String raw) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        String original = raw.trim();
        Matcher english = ABBREVIATED_COEFFICIENT.matcher(original);
        if (english.find()) return algebraReading(english.replaceFirst("four "));
        Matcher mandarin = MANDARIN_COEFFICIENT_HOMOPHONE.matcher(original);
        if (!mandarin.find()) return null;
        char first = original.charAt(0);
        String number = first == '轻' || first == '輕' ? "七" : "五";
        return algebraReading(mandarin.replaceFirst(number));
    }

    private static String reviewAlgebraDivision(String raw) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        String original = raw.trim();
        Matcher division = SPOKEN_GROUPED_DIVISION.matcher(original);
        if (!division.find()) return null;
        String numerator = original.substring(0, division.start());
        String reading = numerator;
        if (numerator.equalsIgnoreCase("n")) {
            reading = "nine";
        } else if (TWELVE_WITH_SPELLING_TAIL.matcher(numerator).matches()) {
            reading = "twelve";
        } else {
            reading = MISHEARD_N_NAME.matcher(numerator).replaceFirst("$1N");
        }
        reading += JOINED_EQUALS_AFTER_CLOSE.matcher(original.substring(division.start())).replaceFirst("$1 equals ");
        return reading.equals(original) ? null : algebraDivisionReading(reading);
    }

    private static String algebraDivisionReading(String reading) {
        reading = spellAlgebraLetters(MISHEARD_R_NAME.matcher(reading.trim()).replaceAll("$1R"));
        String equation = reviewEquation(reading);
        Matcher division = GROUPED_ALGEBRA_DIVISION.matcher(equation);
        if (!ALGEBRA_EQUALITY.matcher(equation).matches() || !division.matches()) return null;
        if (!SINGLE_TERM_DIVISOR.matcher(division.group(1)).matches()) {
            // Both recognizers can omit a spoken case cue. In a compound division,
            // require a cue for every variable before comparing the readings.
            if (!hasCaseForEveryVariable(reading, equation)) return null;
        }
        return equation;
    }

    private static String reviewAlgebraCase(String raw) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        String original = raw.trim();
        String repaired = MISHEARD_CASE_CUE.matcher(original).replaceAll("$1case ");
        repaired = REPEATED_CASE_NAME.matcher(repaired).replaceAll("$1K");
        // Only the first reading may interpret "to" as a proposed coefficient.
        // The independent reading must supply the coefficient explicitly.
        repaired = AMBIGUOUS_TWO_COEFFICIENT.matcher(repaired).replaceAll("$1 two ");
        repaired = MISHEARD_R_NAME.matcher(repaired).replaceAll("$1R");
        repaired = CASED_POWER_NOUN.matcher(repaired).replaceAll("$1d");
        return repaired.equals(original) ? null : casedAlgebraReading(repaired);
    }

    private static String casedAlgebraReading(String spoken) {
        String reading = spellAlgebraLetters(spoken.trim());
        reading = HOMOPHONE_COEFFICIENT.matcher(reading).replaceAll("$1four ");
        reading = CASED_POWER_NOUN.matcher(reading).replaceAll("$1d");
        String equation = reviewEquation(reading);
        return CASED_ALGEBRA_EQUATION.matcher(equation).matches() && hasCaseForEveryVariable(reading, equation)
            ? equation : null;
    }

    private static boolean hasCaseForEveryVariable(String reading, String equation) {
        long variables = equation.chars().filter(c -> c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z').count();
        return CASED_LETTER.matcher(reading).results().count() == variables;
    }

    private static VoicePhraseHints.Change confirmAlgebraDivision(String formatted, String expected, String alternate) {
        return expected.equals(algebraDivisionReading(alternate)) && !expected.equals(formatted)
            ? new VoicePhraseHints.Change(0, formatted.length(), formatted, expected) : null;
    }

    private static VoicePhraseHints.Change confirmAlgebra(String formatted, String expected, String spoken) {
        String hearing = PAUSED_CASE_COEFFICIENT.matcher(spellAlgebraLetters(spoken.trim())).replaceAll("$1 ");
        // A letter can be intentional. Require both readings to agree on the
        // entire expression after allowing for the suspected coefficient or numerator.
        return expected.equals(reviewEquation(hearing))
            ? new VoicePhraseHints.Change(0, formatted.length(), formatted, expected) : null;
    }

    private static String algebraReading(String spoken) {
        String formula = formatExpression(spoken);
        return !formula.equals(spoken) && ALGEBRA_EQUALITY.matcher(formula).matches() ? formula : null;
    }

    private static String spellLetterNames(String reading, Pattern pattern, Map<String, String> names) {
        Matcher matcher = pattern.matcher(reading);
        if (!matcher.find()) return reading;
        StringBuffer spelled = new StringBuffer(reading.length());
        do {
            String name = matcher.group(2).toLowerCase(Locale.ROOT).replaceAll(ENGLISH_SPACE, " ");
            matcher.appendReplacement(spelled, matcher.group(1) + names.get(name));
        } while (matcher.find());
        return matcher.appendTail(spelled).toString();
    }

    private static String spellAlgebraLetters(String text) {
        String reading = spellLetterNames(text, NAMED_MANDARIN_LETTER, MANDARIN_LETTER_NAMES);
        return spellLetterNames(reading, NAMED_ENGLISH_LETTER, ENGLISH_LETTER_NAMES);
    }

    private static VoicePhraseHints.Change suggestAlgebraOperand(String text) {
        if (LITERAL_NOTE.matcher(text).find()) return null;
        String original = text.trim();
        String reading = spellAlgebraLetters(original);
        boolean namedLetter = !reading.equals(original);
        // Let the number review settle an ambiguous numerator before proposing a complete formula.
        if (namedLetter && MISHEARD_NUMERATOR.matcher(original).find()) return null;
        reading = PAUSED_CASE_COEFFICIENT.matcher(reading).replaceAll("$1 ");
        String recoveredNumber = recoverPartialEnglishNumber(reading, MIXED_DIGIT_WORD);
        if (recoveredNumber == null) recoveredNumber = recoverPartialEnglishNumber(reading, MIXED_COEFFICIENT_WORD);
        if (recoveredNumber != null) reading = recoveredNumber;

        // A partial numeral and a misspelled bracket can occur in the same recording.
        // Apply the spelling repairs together only when the entire expression parses.
        VoicePhraseHints.Change bracket = suggestEnglishBracket(reading);
        String brackets = bracket == null ? reading
            : reading.substring(0, bracket.start) + bracket.spelling + reading.substring(bracket.end);
        String repaired = HOMOPHONE_COEFFICIENT.matcher(brackets).replaceAll("$1four ");
        // A bracket typo on its own still uses the existing localized suggestion.
        if (reading.equals(original) && repaired.equals(brackets)) return null;
        String formula = formatExpression(repaired);
        if (formula.equals(repaired) || !(ALGEBRA_EQUALITY.matcher(formula).matches()
                || namedLetter && NAMED_LETTER_POWER.matcher(formula).matches())) return null;
        int start = text.indexOf(original);
        return new VoicePhraseHints.Change(start, start + original.length(), original, formula);
    }

    private static String checkedOrdinalReading(String body, Matcher ordinal) {
        int cardinal = ENGLISH_ORDINALS.indexOf(ordinal.group(1).toLowerCase(Locale.ROOT));
        return checkedReading(body.substring(0, ordinal.start(1)) + cardinal, Equality.TRUE);
    }

    private static String reviewEquation(String text) {
        return withoutFinalPeriod(formatExpression(text.trim()));
    }

    private static String withoutFinalPeriod(String text) {
        int end = text.length();
        return end > 0 && "。.．".indexOf(text.charAt(end - 1)) >= 0 ? text.substring(0, end - 1) : text;
    }

    private static final class EnglishNumberReview {
        final ExpressionSpan target;
        final boolean labeled;
        final String before;
        final String expected;
        final boolean ambiguousResult;

        EnglishNumberReview(ExpressionSpan target, boolean labeled, String before, String expected, boolean ambiguousResult) {
            this.target = target;
            this.labeled = labeled;
            this.before = before;
            this.expected = expected;
            this.ambiguousResult = ambiguousResult;
        }

        VoicePhraseHints.Change confirm(String formatted, String spoken) {
            if (LITERAL_NOTE.matcher(spoken).find()) return null;
            ExpressionSpan alternate = numberReviewSpan(spoken, labeled);
            if (alternate == null || alternate.needsBoundaryConfirmation) return null;
            String after = reviewEquation(alternate.in(spoken));
            boolean confirmed = expected == null ? confirmsScaleChange(before, after) : expected.equals(after);
            return confirmed ? target.replacement(formatted, after, labeled) : null;
        }
    }

    private static boolean confirmsScaleChange(String before, String after) {
        if (checkEquality(after) != Equality.TRUE) return false;
        Matcher given = REVIEW_EQUALITY.matcher(before);
        Matcher heard = REVIEW_EQUALITY.matcher(after);
        if (!given.matches() || !heard.matches() || given.group(5) != null || given.group(7) != null) return false;
        for (int group : new int[]{1, 4, 6}) {
            String left = given.group(group);
            String right = heard.group(group);
            if (left == null || right == null || left.equals(right)
                    || !REVIEW_WHOLE.matcher(left).matches() || !REVIEW_WHOLE.matcher(right).matches()) continue;
            if (left.startsWith("−") != right.startsWith("−")
                    || reviewValue(left).longValue() % 100 != reviewValue(right).longValue() % 100) continue;
            if (before.substring(0, given.start(group)).equals(after.substring(0, heard.start(group)))
                    && before.substring(given.end(group)).equals(after.substring(heard.end(group)))) return true;
        }
        return false;
    }

    private static NumberReview reviewSpokenNumber(String raw, String formatted) {
        NumberReview malformed = reviewMalformedNumber(formatted);
        if (malformed != null) return malformed;
        NumberReview denominator = reviewDenominator(raw, formatted);
        if (denominator != null) return denominator;
        NumberReview inflated = reviewInflatedMultiplier(raw, formatted);
        return inflated == null ? reviewInterruptedMultiplication(formatted) : inflated;
    }

    private static NumberReview reviewDenominator(String raw, String formatted) {
        if (!RUN_TOGETHER_DENOMINATOR.matcher(raw).find() || LITERAL_NOTE.matcher(raw).find()) return null;
        boolean labeled = HEADING.matcher(raw).find();
        ExpressionSpan source = numberReviewSpan(raw, labeled);
        ExpressionSpan target = numberReviewSpan(formatted, labeled);
        if (source == null || target == null || source.needsBoundaryConfirmation || target.needsBoundaryConfirmation)
            return null;
        String body = source.in(raw).trim();
        Matcher denominator = RUN_TOGETHER_DENOMINATOR.matcher(body);
        if (!denominator.find()) return null;
        String reading = body.substring(0, denominator.start()) + denominator.group(1) + "0"
            + body.substring(denominator.end());
        if (denominator.find()) return null;
        // ITN can join a digit and 10 when the audio says a multiple of ten.
        // Only ask for a reread when the complete equation supports that one change.
        String before = formatWithGrouping(body);
        if (before.equals(body) || before.indexOf('=') < 0 || consistentArithmetic(before)) return null;
        String after = formatWithGrouping(reading);
        return consistentArithmetic(after) ? new NumberReview(target, labeled, false, after, null) : null;
    }

    private static String formatWithGrouping(String text) {
        String rendered = formatExpression(text);
        return rendered.equals(text) ? formatExpression(text, true) : rendered;
    }

    private static NumberReview reviewInterruptedMultiplication(String text) {
        if (!MISHEARD_TIMES_SEVEN.matcher(text).find()) return null;
        ExpressionSpan span = singleLabeledExpression(text);
        if (span == null) return null;
        String equation = interruptedMultiplication(span.in(text));
        // Use the arithmetic check to screen the hypothesis. Only a reread can confirm it.
        return equation == null ? null : new NumberReview(span, true, true, equation, null);
    }

    private static String interruptedMultiplication(String reading) {
        Matcher operator = MISHEARD_TIMES_SEVEN.matcher(reading);
        if (!operator.find()) return null;
        String repaired = reading.substring(0, operator.start()) + "乘以七" + reading.substring(operator.end());
        return operator.find() ? null : checkedReading(repaired, Equality.TRUE);
    }

    /** An invalid numeral may be reviewed only when a second decode confirms the complete equation. */
    private static NumberReview reviewMalformedNumber(String text) {
        Matcher number = MALFORMED_NUMBER.matcher(text);
        if (!number.find()) return null;
        Matcher heading = HEADING.matcher(text);
        boolean labeled = heading.find();
        ExpressionSpan span = numberReviewSpan(text, labeled);
        if (span == null || !number.region(span.start, span.end).find()) return null;
        boolean bareScale = number.group(1) != null;
        boolean missingMultiplier = number.group(2) != null;
        boolean copied = labeled && COPYING_WRONG_EXAMPLE.matcher(text).region(0, heading.start()).find();
        if (LITERAL_NOTE.matcher(text).find() && !(copied && (bareScale || missingMultiplier))) return null;
        String replacement = missingMultiplier ? "乘以一" : bareScale ? "一" : "十";
        String prefix = text.substring(span.start, number.start());
        boolean multiplier = missingMultiplier || bareScale && (prefix.endsWith("乘") || prefix.endsWith("乘以"));
        if (multiplier && BLANK_MULTIPLIER.matcher(text).find()) return null;
        String candidate = prefix + replacement
            + text.substring(number.end(), span.end);
        if (number.find()) return null;
        Equality expected = copied ? Equality.FALSE : Equality.TRUE;
        String equation = checkedReading(candidate, expected);
        String withEleven = multiplier ? reviewElevenWithMultiplier(candidate, expected) : null;
        return equation == null && withEleven == null ? null
            : new NumberReview(span, labeled, multiplier, equation, withEleven);
    }

    private static NumberReview reviewInflatedMultiplier(String raw, String formatted) {
        Matcher factor = MISHEARD_ONE_HUNDRED_MILLION.matcher(raw);
        if (!factor.find()) return null;
        ExpressionSpan source = labeledExpression(raw);
        ExpressionSpan target = labeledExpression(formatted);
        if (source == null || target == null || !factor.region(source.start, source.end).find()) return null;
        String original = target.in(formatted);
        if (!formatExpression(source.in(raw)).equals(original) || checkEquality(original) != Equality.FALSE
            || BLANK_MULTIPLIER.matcher(raw).find()) return null;
        Matcher label = HEADING.matcher(raw);
        if (!label.find()) return null;
        boolean copied = COPYING_WRONG_EXAMPLE.matcher(raw).region(0, label.start()).find();
        if (LITERAL_NOTE.matcher(raw).find() && !copied) return null;
        String reading = raw.substring(source.start, factor.start()) + "乘以一" + raw.substring(factor.end(), source.end);
        if (factor.find()) return null;
        Equality expected = copied ? Equality.FALSE : Equality.TRUE;
        String equation = checkedReading(reading, expected);
        String withEleven = reviewElevenWithMultiplier(reading, expected);
        return equation == null && withEleven == null ? null : new NumberReview(target, true, true, equation, withEleven);
    }

    private static String checkedReading(String reading, Equality expected) {
        String equation = formatExpression(reading);
        return checkEquality(equation) == expected ? equation : null;
    }

    private static String reviewElevenWithMultiplier(String candidate, Equality expected) {
        // A missing multiplier can occur alongside 十亿 heard for 十一.
        // The second reading must still confirm the complete expression.
        Matcher scale = MISHEARD_SCALE.matcher(candidate);
        if (!scale.find() || scale.group(1) != null) return null;
        int start = scale.start();
        int end = scale.end();
        return scale.find() ? null : checkedReading(candidate.substring(0, start) + "十一" + candidate.substring(end), expected);
    }

    private static ExpressionSpan numberReviewSpan(String text, boolean labeled) {
        if (labeled) return labeledExpression(text);
        return HEADING.matcher(text).find() ? null : new ExpressionSpan(0, text.length(), "", false);
    }

    private static final class NumberReview {
        final ExpressionSpan span;
        final boolean labeled;
        final boolean multiplier;
        final String equation;
        final String withEleven;

        NumberReview(ExpressionSpan span, boolean labeled, boolean multiplier, String equation, String withEleven) {
            this.span = span;
            this.labeled = labeled;
            this.multiplier = multiplier;
            this.equation = equation;
            this.withEleven = withEleven;
        }

        VoicePhraseHints.Change confirm(String note, String heard) {
            if (!heard.equals(equation) && !heard.equals(withEleven)) return null;
            return span.replacement(note, heard, labeled);
        }
    }

    /** The second transcript must confirm the one short integer that makes the equation hold. */
    private static VoicePhraseHints.Change reviewOneOrTen(String formatted) {
        if (!ONE_OR_TEN.matcher(formatted).find()) return null;
        ExpressionSpan span = singleLabeledExpression(formatted);
        if (span == null || checkEquality(span.in(formatted)) != Equality.FALSE) return null;
        Matcher numbers = ONE_OR_TEN.matcher(formatted).region(span.start, span.end);
        VoicePhraseHints.Change correction = null;
        while (numbers.find()) {
            String heard = numbers.group();
            VoicePhraseHints.Change alternative = new VoicePhraseHints.Change(numbers.start(), numbers.end(),
                heard, heard.equals("1") ? "10" : "1");
            if (checkEquality(span.replacing(formatted, alternative)) != Equality.TRUE) continue;
            if (correction != null) return null;
            correction = alternative;
        }
        return correction;
    }

    private static final class ExpressionSpan {
        final int start;
        final int end;
        final String comma;
        final boolean needsBoundaryConfirmation;

        ExpressionSpan(int start, int end, String comma, boolean needsBoundaryConfirmation) {
            this.start = start;
            this.end = end;
            this.comma = comma;
            this.needsBoundaryConfirmation = needsBoundaryConfirmation;
        }

        String in(String text) {
            return text.substring(start, end);
        }

        String replacing(String text, VoicePhraseHints.Change change) {
            return text.substring(start, change.start) + change.spelling + text.substring(change.end, end);
        }

        VoicePhraseHints.Change replacement(String text, String equation, boolean labeled) {
            String space = labeled && " \t　".indexOf(text.charAt(start - 1)) < 0 ? " " : "";
            return new VoicePhraseHints.Change(start, end, in(text), space + equation + comma);
        }
    }

    private static ExpressionSpan singleLabeledExpression(String note) {
        // For the older review paths preserve the literal-note rule for both readings.
        return LITERAL_NOTE.matcher(note).find() ? null : labeledExpression(note);
    }

    private static ExpressionSpan labeledExpression(String note) {
        Matcher label = HEADING.matcher(note);
        if (!label.find()) return null;
        int boundary = noteEnd(note, NOTE_BOUNDARY.matcher(note), label.end());
        int start = afterHeadingPause(note, label.end());
        if (start >= boundary) return null;
        int end = equationEnd(note, start, boundary);
        if (label.find()) return null;
        int inferred = inferredNoteStart(note, start, boundary);
        boolean needsBoundaryConfirmation = inferred < end;
        end = Math.min(end, inferred);
        String comma = end < boundary ? inferredComma(note, end) : "";
        while (start < end && " \t　".indexOf(note.charAt(start)) >= 0) start++;
        while (end > start && " \t　".indexOf(note.charAt(end - 1)) >= 0) end--;
        return start == end ? null : new ExpressionSpan(start, end, comma, needsBoundaryConfirmation);
    }

    private static boolean looksLikeFlattenedFraction(String before, String after) {
        int slash = after.indexOf('/');
        String numerator = after.substring(0, slash);
        String denominator = after.substring(slash + 1);
        String digits = before.endsWith("%") ? before.substring(0, before.length() - 1) : before;
        int prefix = digits.length() - numerator.length();
        if (prefix <= 0 || prefix > denominator.length() || !digits.endsWith(numerator)) return false;
        return denominator.startsWith(digits.substring(0, prefix))
            && denominator.substring(prefix).chars().allMatch(digit -> digit == '0');
    }

    private static boolean worthReviewingNumber(String before, String after) {
        if (LARGE_FRACTION.matcher(after).matches() && WHOLE_OR_PERCENT.matcher(before).matches()) return true;
        Matcher first = LONG_VALUE.matcher(before);
        Matcher second = LONG_VALUE.matcher(after);
        if (!first.matches() || !second.matches()) return false;
        String firstWhole = first.group(1);
        String secondWhole = second.group(1);
        return secondWhole.length() >= 4 && secondWhole.length() > firstWhole.length()
            && java.util.Objects.equals(first.group(2), second.group(2))
            && (insertsOnlyZeroes(firstWhole, secondWhole) || insertsImpliedTen(firstWhole, secondWhole));
    }

    private static boolean insertsImpliedTen(String before, String after) {
        int tens = after.length() - 2;
        return after.charAt(tens - 1) == '0' && after.charAt(tens) == '1'
            && insertsOnlyZeroes(before, after.substring(0, tens) + after.charAt(tens + 1));
    }

    private static boolean insertsOnlyZeroes(String before, String after) {
        int from = 0;
        for (int to = 0; to < after.length(); to++) {
            char digit = after.charAt(to);
            if (from < before.length() && before.charAt(from) == digit) from++;
            else if (digit != '0') return false;
        }
        return from == before.length();
    }

    /** Returns complete, mutually exclusive alternatives for the speaker to confirm. */
    static List<VoicePhraseHints.Change> suggestCorrections(String text) {
        VoicePhraseHints.Change primary = suggestCorrection(text);
        if (text.length() > 160 || LITERAL_NOTE.matcher(text).find()) {
            return primary == null ? List.of() : List.of(primary);
        }
        String original = text.trim();
        String reading = withoutFinalPeriod(original);
        boolean namedGroup = GROUP_SUFFIX.matcher(text).find();
        if (primary == null) {
            if (namedGroup) {
                List<VoicePhraseHints.Change> scopes = fractionProductScopes(text, original, reading);
                if (!scopes.isEmpty()) return scopes;
            }
            VoicePhraseHints.Change absolute = suggestUngroupedAbsoluteValue(text, original, reading);
            if (absolute != null) return List.of(absolute);
            return reading.contains("分之") ? algebraFractionChoices(text, original, reading) : List.of();
        }
        Matcher joules = JOULE_WORD.matcher(reading);
        Matcher energy = ENERGY_RESULT_HEADING.matcher(reading);
        boolean declaredEnergyUnit = energy.lookingAt() && energy.group(1) != null;
        if (primary.before.equals(original) && primary.spelling.endsWith(" J")
                && !declaredEnergyUnit && joules.find()) {
            // The measured reading stays first. Also let the speaker recover the homophone.
            return List.of(primary, new VoicePhraseHints.Change(primary.start, primary.end, original,
                replaceUnitWord(original, joules, "jewel")));
        }
        if (!namedGroup || !primary.before.equals(original) || !consistentArithmetic(primary.spelling)) {
            return List.of(primary);
        }
        String wholeSum = checkedSumMultiplier(reading);
        if (wholeSum == null || wholeSum.equals(primary.spelling)) return List.of(primary);
        return List.of(primary, new VoicePhraseHints.Change(primary.start, primary.end, primary.before, wholeSum));
    }

    private static VoicePhraseHints.Change suggestUngroupedAbsoluteValue(String text, String original, String reading) {
        if (ABSOLUTE_SCALE_DIGITS.matcher(reading).find() || !formatExpression(original).equals(original)) return null;
        String formula = numericAbsoluteEquation(reading);
        if (formula == null) return null;
        int start = text.indexOf(original);
        return new VoicePhraseHints.Change(start, start + original.length(), original, formula);
    }

    private static String absoluteEquationForNumberReview(String raw, String formatted) {
        // The digit-normalized pass can make the same place-value error on both sides.
        if (!canCheckAbsoluteDraft(raw, formatted) || !ABSOLUTE_SCALE_DIGITS.matcher(raw).find()) return null;
        return numericAbsoluteEquation(raw.trim());
    }

    private static boolean canCheckAbsoluteDraft(String raw, String formatted) {
        return raw.length() <= 160 && formatted.equals(raw) && !LITERAL_NOTE.matcher(raw).find();
    }

    private static String numericAbsoluteEquation(String reading) {
        String formula = parsedAbsoluteEquation(reading);
        return formula != null && consistentAbsoluteArithmetic(formula) ? formula : null;
    }

    private static boolean consistentAbsoluteArithmetic(String formula) {
        return consistentArithmetic(ABSOLUTE_NUMBER.matcher(formula).replaceAll("($1)"));
    }

    private static String parsedAbsoluteEquation(String reading) {
        if (reading.length() > 160) return null;
        String ungrouped = ENGLISH_GROUPED_INTEGER.matcher(withoutFinalPeriod(reading))
            .replaceAll(match -> match.group().replace(",", ""));
        String spaced = JOINED_ABSOLUTE_WORD.matcher(ungrouped).replaceAll("$1 ");
        Matcher phrase = UNGROUPED_ABSOLUTE_VALUE.matcher(spaced);
        if (!phrase.find()) return null;
        String grouped = phrase.replaceAll(match -> Matcher.quoteReplacement("absolute value (" + match.group(1) + ")"));
        String formula = formatExpression(grouped);
        return ABSOLUTE_NUMBER.matcher(formula).find() && formula.indexOf('=') >= 0 ? formula : null;
    }

    private static boolean spellsAbsoluteScale(String reading) {
        return ABSOLUTE_SCALE_WORD.matcher(reading).find() && !ABSOLUTE_SCALE_DIGITS.matcher(reading).find();
    }

    private static String absoluteFormulaShape(String formula) {
        return EXACT_DECIMAL.matcher(formula).replaceAll("#");
    }

    private static String absoluteRecoveryShape(String raw, String parsed) {
        if (parsed == null) {
            String spaced = JOINED_ABSOLUTE_WORD.matcher(raw).replaceAll("$1 ");
            spaced = JOINED_ABSOLUTE_OPERATOR.matcher(spaced).replaceAll("$1 ");
            spaced = ABSOLUTE_EQUALS_TO.matcher(spaced).replaceAll("equals ");
            // Placeholder values identify number slots. They never become suggested operands.
            String repaired = JOINED_ABSOLUTE_NUMBER.matcher(spaced).replaceAll("1");
            repaired = DAMAGED_ABSOLUTE_NUMBER.matcher(repaired).replaceAll("1");
            if (!repaired.equals(raw)) parsed = parsedAbsoluteEquation(repaired.trim());
        }
        if (parsed == null) return null;
        String shape = absoluteFormulaShape(parsed);
        return ABSOLUTE_REVIEW_SHAPE.matcher(shape).matches() ? shape : null;
    }

    private static String parsedAbsoluteReread(String spoken) {
        if (spoken.length() > 160) return null;
        String equality = ABSOLUTE_EQUALS_TO.matcher(spoken).replaceAll("equals ");
        String spaced = JOINED_ABSOLUTE_SCALE.matcher(equality).replaceAll("$1 ");
        String expanded = SPOKEN_ABSOLUTE_HUNDREDS.matcher(spaced).replaceAll(match -> {
            long hundreds = englishInteger(match.group(1).toLowerCase(Locale.ROOT));
            if (hundreds < 10) return match.group();
            long units = match.group(2) == null ? 0 : englishInteger(match.group(2).toLowerCase(Locale.ROOT));
            return Long.toString(hundreds * 100 + units);
        });
        return expanded.equals(spoken) ? null : parsedAbsoluteEquation(expanded);
    }

    static boolean canReviewAbsolutePlaceValue(String raw, String formatted) {
        return canCheckAbsoluteDraft(raw, formatted)
            && absoluteRecoveryShape(raw, parsedAbsoluteEquation(raw.trim())) != null;
    }

    static VoicePhraseHints.Change crossCheckedAbsolutePlaceValue(
            String raw, String formatted, String spoken, String independent) {
        if (!canCheckAbsoluteDraft(raw, formatted) || spoken.isBlank()) return null;
        String initial = parsedAbsoluteEquation(raw.trim());
        String lexical = parsedAbsoluteEquation(spoken.trim());
        String precision = parsedAbsoluteEquation(independent.trim());
        String reread = lexical != null ? lexical : parsedAbsoluteReread(spoken.trim());
        String otherReread = precision != null ? precision : parsedAbsoluteReread(independent.trim());
        if (reread != null && reread.equals(otherReread) && consistentAbsoluteArithmetic(reread)
                && absoluteFormulaShape(reread).equals(absoluteRecoveryShape(raw, initial))) {
            return new VoicePhraseHints.Change(0, formatted.length(), formatted, reread);
        }
        // An incomplete precision reading can still leave the original numbers verified.
        if (initial == null || !ABSOLUTE_SCALE_DIGITS.matcher(raw).find() || !consistentAbsoluteArithmetic(initial)
                || reread != null && !initial.equals(reread)
                || otherReread != null && !initial.equals(otherReread)
                || !initial.equals(precision) && !(initial.equals(lexical) && spellsAbsoluteScale(spoken))) return null;
        return new VoicePhraseHints.Change(0, formatted.length(), formatted, initial);
    }

    private static List<VoicePhraseHints.Change> algebraFractionChoices(String text, String original, String reading) {
        if (!formatExpression(original).equals(original)) return List.of();
        String formula = algebraFractionReading(reading);
        if (formula == null) return List.of();
        int start = text.indexOf(original);
        int end = start + original.length();
        VoicePhraseHints.Change first = new VoicePhraseHints.Change(start, end, original, formula);
        if (EXPLICIT_LETTER_CASE.matcher(reading).find()) return List.of(first);
        String lowercase = inferredVariableCase(formula);
        return lowercase.equals(formula) ? List.of(first)
            : List.of(first, new VoicePhraseHints.Change(start, end, original, lowercase));
    }

    private static String algebraFractionReading(String reading) {
        String spelled = FRACTION_LETTER_PAUSE.matcher(spellAlgebraLetters(reading)).replaceAll("$1 ");
        SpokenFormula parser = new SpokenFormula(spelled, false, true);
        String formula = parser.parse(true, Grouping.EXPLICIT);
        return parser.at == spelled.length() && parser.hasAlgebraFraction && !parser.hasUnits ? formula : null;
    }

    static boolean canRecheckFractionVariable(String raw, VoicePhraseHints.Change choice) {
        FractionVariable reading = FractionVariable.read(raw);
        return reading != null && (choice == null
            || raw.trim().equals(choice.before) && choice.spelling.equals(reading.formula()));
    }

    static List<VoicePhraseHints.Change> recheckedFractionVariable(String raw, String formatted, String spoken) {
        FractionVariable original = FractionVariable.read(raw);
        FractionVariable alternate = FractionVariable.read(spoken);
        if (original == null || alternate == null || !alternate.hasLetter() || original.letter == alternate.letter
                || !original.template.equals(alternate.template)) return List.of();
        VoicePhraseHints.Change proposed = new VoicePhraseHints.Change(0, formatted.length(), formatted, alternate.formula());
        if (!original.hasLetter()) return List.of(proposed);
        // A different recognizer can recover a letter, but agreement on the other
        // operands does not prove which letter was said. Keep both readings.
        VoicePhraseHints.Change given = new VoicePhraseHints.Change(0, formatted.length(), formatted, original.formula());
        return List.of(given, proposed);
    }

    private static final class FractionVariable {
        final String template;
        final char letter;
        final int position;

        FractionVariable(String template, char letter, int position) {
            this.template = template;
            this.letter = letter;
            this.position = position;
        }

        static FractionVariable read(String text) {
            if (text.length() > 160 || !text.contains("分之") || LITERAL_NOTE.matcher(text).find()) return null;
            String reading = withoutFinalPeriod(text.trim());
            Matcher named = MANDARIN_CASED_VARIABLE.matcher(reading);
            if (!named.find()) return null;
            int start = named.start(2);
            char letter = named.group(2).charAt(0);
            boolean lower = LOWERCASE_LABEL.matcher(named.group(1)).matches();
            char placeholder = lower ? 'q' : 'Q';
            if (named.find()) return null;
            String template = algebraFractionReading(reading.substring(0, start) + placeholder + reading.substring(start + 1));
            if (template == null) return null;
            int position = template.indexOf(placeholder);
            String lowerTemplate = template.toLowerCase(Locale.ROOT);
            if (position < 0 || lowerTemplate.indexOf('q') != position || lowerTemplate.lastIndexOf('q') != position)
                return null;
            return new FractionVariable(template, lower ? Character.toLowerCase(letter)
                : Character.toUpperCase(letter), position);
        }

        boolean hasLetter() {
            return letter >= 'a' && letter <= 'z' || letter >= 'A' && letter <= 'Z';
        }

        String formula() {
            return template.substring(0, position) + letter + template.substring(position + 1);
        }
    }

    private static String inferredVariableCase(String formula) {
        StringBuilder alternative = new StringBuilder(formula);
        for (int i = 0; i < formula.length(); i++) {
            char letter = formula.charAt(i);
            if (letter < 'A' || letter > 'Z') continue;
            char lowercase = Character.toLowerCase(letter);
            // Preserve distinct variables if both spellings are present.
            if (formula.indexOf(lowercase) >= 0) return formula;
            alternative.setCharAt(i, lowercase);
        }
        return alternative.toString();
    }

    private static VoicePhraseHints.Change suggestCorrection(String text) {
        VoicePhraseHints.Change heading = suggestMisheardHeading(text);
        if (heading != null) return heading;
        VoicePhraseHints.Change scale = suggestMisheardScale(text);
        if (scale != null) return scale;
        VoicePhraseHints.Change operator = suggestMisheardOperator(text);
        if (operator != null) return operator;
        VoicePhraseHints.Change powerProduct = suggestPoweredMultiplication(text);
        if (powerProduct != null) return powerProduct;
        VoicePhraseHints.Change joined = suggestJoinedFormula(text);
        if (joined != null) return joined;
        VoicePhraseHints.Change mixed = suggestMixedFraction(text);
        if (mixed != null) return mixed;
        if (text.length() > 160) return null;
        VoicePhraseHints.Change measuredResult = suggestMeasuredResult(text);
        if (measuredResult != null) return measuredResult;
        VoicePhraseHints.Change algebra = suggestAlgebraOperand(text);
        if (algebra != null) return algebra;
        VoicePhraseHints.Change change = suggestClosingBracket(text);
        if (change == null) change = suggestEnglishBracket(text);
        if (change == null) change = suggestIndexedLetter(text);
        if (change != null) {
            String original = text.trim();
            if (!formatExpression(original).equals(original)) return null;
            String alternate = (text.substring(0, change.start) + change.spelling + text.substring(change.end)).trim();
            if (!formatExpression(alternate).equals(alternate)) return change;
        }
        VoicePhraseHints.Change script = suggestLetterScript(text);
        if (script != null) return script;
        VoicePhraseHints.Change coefficient = suggestCoefficientCase(text);
        if (coefficient != null) return coefficient;
        GroupedMultiplication grouped = groupedMultiplication(text);
        if (grouped != null) return grouped.needsNumberReview() ? null : grouped.correction;
        String original = text.trim();
        if (GROUP_SUFFIX.matcher(original).find() && !hasParallelGroups(original)) {
            String proposal = formatExpression(original, true);
            if (!proposal.equals(original) && consistentArithmetic(proposal)) {
                int start = text.indexOf(original);
                return new VoicePhraseHints.Change(start, start + original.length(), original, proposal);
            }
        }
        VoicePhraseHints.Change compound = suggestCompoundFormula(text);
        if (compound != null) return compound;
        VoicePhraseHints.Change fraction = suggestFractionWithoutFiller(text);
        if (fraction != null) return fraction;
        VoicePhraseHints.Change boundary = formulaBoundary(text);
        return boundary == null || INSERTED_ONE.matcher(boundary.before).find() ? null : boundary;
    }

    private static VoicePhraseHints.Change suggestMeasuredResult(String text) {
        if (LITERAL_NOTE.matcher(text).find()) return null;
        String original = text.trim();
        // An ordinal such as "eighth" can otherwise look like a number followed by hours.
        if (BARE_RESULT_ORDINAL.matcher(original).find()) return null;
        Matcher energy = ENERGY_RESULT_HEADING.matcher(original);
        Matcher inventory = JEWEL_COUNT_HEADING.matcher(original);
        boolean energyResult = energy.lookingAt();
        boolean jewelCount = inventory.lookingAt();
        Matcher heading = energyResult ? energy : jewelCount ? inventory : HEADING.matcher(original);
        boolean labeled = heading.lookingAt();
        String label = labeled ? heading.group() + " " : "";
        String input = withoutFinalPeriod(original.substring(labeled ? afterHeadingPause(original, heading.end()) : 0));
        String declaredUnit = null;
        if (energyResult && energy.group(1) != null) {
            declaredUnit = energy.group(1).toLowerCase(Locale.ROOT).startsWith("k") ? "kJ" : "J";
        }
        Matcher equality = OPERATOR.matcher(input);
        while (equality.find()) {
            if (operatorSymbol(equality) != '=') continue;
            String left = input.substring(0, equality.start()).trim();
            String right = input.substring(equality.end()).trim();
            if (!simpleNamedScopes(left)) return null;
            Matcher jewels = JEWEL_WORD.matcher(right);
            if (energyResult && jewels.find()) right = replaceUnitWord(right, jewels, "joule");
            right = JOINED_LENGTH_UNIT_POWER.matcher(right).replaceFirst("$1 $2");
            SpokenFormula amount = new SpokenFormula(right);
            Operand result = amount.operand();
            if (result == null || amount.at != right.length()) return null;
            int unitStart = result.text.indexOf(' ');
            String value = unitStart < 0 ? result.text : result.text.substring(0, unitStart);
            String unit = unitStart < 0 ? declaredUnit : result.text.substring(unitStart + 1);
            if (unit == null || declaredUnit != null && !declaredUnit.equals(unit)) return null;
            if (energyResult && !unit.equals("J") && !unit.equals("kJ")) return null;
            if (!MEASURED_RESULT_VALUE.matcher(value).matches()) return null;
            SpokenFormula calculation = new SpokenFormula(left);
            String expression = calculation.parse(false, Grouping.EXPLICIT);
            if (expression == null || calculation.at != left.length() || !calculation.hasMath
                    || calculation.hasUnits || !consistentArithmetic(expression + "=" + value)) return null;
            String suggestion = label + expression + "=" + value + " " + unit;
            if (jewelCount) {
                Matcher joules = JOULE_WORD.matcher(withoutFinalPeriod(original));
                if (!unit.equals("J") || !joules.find()) return null;
                suggestion = replaceUnitWord(original, joules, "jewel");
            }
            int start = text.indexOf(original);
            return new VoicePhraseHints.Change(start, start + original.length(), original, suggestion);
        }
        return null;
    }

    private static String replaceUnitWord(String text, Matcher word, String noun) {
        return text.substring(0, word.start()) + noun + word.group(1).toLowerCase(Locale.ROOT)
            + text.substring(word.end());
    }

    static boolean canRecheckMeasuredResult(String raw) {
        return rateResultForReview(raw) != null;
    }

    static VoicePhraseHints.Change recheckedMeasuredResult(String raw, String formatted, String spoken) {
        VoicePhraseHints.Change candidate = rateResultForReview(raw);
        if (candidate == null || spoken.length() > 160) return null;
        VoicePhraseHints.Change heard = suggestMeasuredResult(spoken);
        if (heard == null || !candidate.spelling.equals(heard.spelling)) return null;
        return new VoicePhraseHints.Change(0, formatted.length(), formatted, heard.spelling);
    }

    private static VoicePhraseHints.Change rateResultForReview(String text) {
        if (text.length() > 160) return null;
        String reading = withoutFinalPeriod(text.trim());
        Matcher damagedUnit = DAMAGED_KILOMETERS_PER_HOUR.matcher(reading);
        // Only the unit is in dispute. The original operands and result must already agree.
        return damagedUnit.find() ? suggestMeasuredResult(damagedUnit.replaceFirst("km/h")) : null;
    }

    static boolean canRecheckEnergyUnit(String raw) {
        return energyUnitForReview(raw) != null;
    }

    static VoicePhraseHints.Change recheckedEnergyUnit(String raw, String formatted, String spoken) {
        VoicePhraseHints.Change candidate = energyUnitForReview(raw);
        if (candidate == null || spoken.length() > 160
                || !EXPLICIT_JOULE.matcher(withoutFinalPeriod(spoken.trim())).find()) return null;
        VoicePhraseHints.Change heard = suggestMeasuredResult(spoken);
        String signature = energyResultSignature(candidate.spelling);
        if (heard == null || signature.isEmpty() || !signature.equals(energyResultSignature(heard.spelling))) {
            return null;
        }
        return new VoicePhraseHints.Change(0, formatted.length(), formatted, candidate.spelling);
    }

    private static VoicePhraseHints.Change energyUnitForReview(String raw) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        String reading = withoutFinalPeriod(raw.trim());
        Matcher heading = ENERGY_RESULT_HEADING.matcher(reading);
        Matcher unclear = UNCLEAR_JOULE.matcher(reading);
        if (!heading.lookingAt() || heading.group(1) != null || !unclear.find()) return null;
        return suggestMeasuredResult(unclear.replaceFirst("joules"));
    }

    private static String energyResultSignature(String formatted) {
        Matcher heading = ENERGY_RESULT_HEADING.matcher(formatted);
        if (!heading.lookingAt() || heading.group(1) != null || !formatted.endsWith(" J")) return "";
        String label = heading.group().replaceFirst("[.:：,，]$", "").trim()
            .replaceAll("[ \t]+", " ").toLowerCase(Locale.ROOT);
        return label + "\n" + formatted.substring(heading.end()).trim();
    }

    private static List<VoicePhraseHints.Change> fractionProductScopes(String text, String original, String reading) {
        if (!FRACTION_BAR.matcher(reading).find() || FRACTION_PLACE_VALUE.matcher(reading).find()
                || !formatExpression(original).equals(original)) return List.of();
        SpokenFormula lexer = new SpokenFormula(reading);
        Operand factor = lexer.operand();
        Matcher times = lexer.take(OPERATOR);
        if (factor == null || !factor.fraction || times == null || operatorSymbol(times) != '×') return List.of();
        Operand left = lexer.operand();
        Matcher plus = lexer.take(OPERATOR);
        if (left == null || !left.fraction || plus == null || operatorSymbol(plus) != '+') return List.of();
        Operand right = lexer.operand();
        Matcher suffix = lexer.take(GROUP_SUFFIX);
        if (right == null || !right.fraction || suffix == null || !suffix.group(1).equals("和")
                || lexer.at != reading.length()) return List.of();
        int start = text.indexOf(original);
        int end = start + original.length();
        String factorTimesSum = factor.text + "×(" + left.text + "+" + right.after('+') + ")";
        String sumOfProduct = "(" + factor.text + "×" + left.after('×') + "+" + right.after('+') + ")";
        return List.of(new VoicePhraseHints.Change(start, end, original, factorTimesSum),
            new VoicePhraseHints.Change(start, end, original, sumOfProduct));
    }

    private static VoicePhraseHints.Change suggestFractionWithoutFiller(String text) {
        if (LITERAL_NOTE.matcher(text).find()) return null;
        String original = text.trim();
        String reading = withoutFinalPeriod(original);
        Matcher filler = FRACTION_TRAILING_FILLER.matcher(reading);
        if (!filler.find()) return null;
        String body = reading.substring(0, filler.start());
        String formula = multiFractionFormula(body);
        if (formula == null || !formatExpression(original).equals(original)) return null;
        int start = text.indexOf(original);
        return new VoicePhraseHints.Change(start, start + original.length(), original, formula);
    }

    private static String multiFractionFormula(String reading) {
        Matcher fractions = CHINESE_FRACTION.matcher(reading);
        if (!fractions.find() || !fractions.find()) return null;
        String formula = formatExpression(reading);
        return !formula.equals(reading) && completeArithmetic(formula) ? formula : null;
    }

    private static String unclearDenominatorTemplate(String raw) {
        if (raw.length() > 160 || LITERAL_NOTE.matcher(raw).find()) return null;
        String reading = withoutFinalPeriod(raw.trim());
        Matcher placeholder = UNCLEAR_DENOMINATOR.matcher(reading);
        if (!placeholder.find()) return null;
        int index = placeholder.start();
        if (placeholder.find()) return null;
        return multiFractionFormula(reading.substring(0, index) + "1" + reading.substring(index + 1));
    }

    private static VoicePhraseHints.Change confirmFractionDenominator(String formatted, String spoken, String template) {
        String reading = withoutFinalPeriod(spoken);
        String formula = multiFractionFormula(reading);
        if (formula == null || formula.equals(formatted)) return null;
        Matcher fractions = CHINESE_FRACTION.matcher(reading);
        while (fractions.find()) {
            // Match the whole reading after masking only the denominator in question.
            String masked = reading.substring(0, fractions.start(1)) + "1" + reading.substring(fractions.end(1));
            if (template.equals(formatExpression(masked))) {
                return new VoicePhraseHints.Change(0, formatted.length(), formatted, formula);
            }
        }
        return null;
    }

    private static VoicePhraseHints.Change boundaryNumberReview(String text) {
        VoicePhraseHints.Change boundary = formulaBoundary(text);
        return boundary != null && INSERTED_ONE.matcher(boundary.before).find() ? boundary : null;
    }

    private static VoicePhraseHints.Change formulaBoundary(String text) {
        if (LITERAL_NOTE.matcher(text).find()) return null;
        Matcher heading = HEADING.matcher(text);
        boolean labeled = heading.find();
        ExpressionSpan span = numberReviewSpan(text, labeled);
        if (span == null || span.needsBoundaryConfirmation) return null;
        String original = withoutFinalPeriod(span.in(text).trim());
        Matcher equals = SPELLED_EQUALITY.matcher(original);
        boolean continuation = equals.lookingAt();
        if (!continuation && (!BARE_BRACKET.matcher(original).find() || !formatExpression(original).equals(original))) {
            return null;
        }
        String reading = continuation ? original.substring(afterHeadingPause(original, equals.end())).trim() : original;

        String proposal = readFormulaBoundary(reading, continuation);
        if (!completeArithmetic(proposal)) return null;
        if (continuation) proposal = "=" + proposal;
        if (proposal.equals(original)) return null;
        if (labeled && heading.end() < span.start) {
            int start = heading.end();
            return new VoicePhraseHints.Change(start, span.end, text.substring(start, span.end), " " + proposal + span.comma);
        }
        return span.replacement(text, proposal, labeled);
    }

    private static String readFormulaBoundary(String reading, boolean continuation) {
        // After a leading equals sign, the previous side cannot disambiguate a named operand.
        if (continuation && !simpleNamedScopes(reading)) {
            String parallel = CompoundFormula.parallelGroups(reading);
            return parallel == null ? CompoundFormula.sumOfNamedFractions(reading) : parallel;
        }
        SpokenFormula parser = new SpokenFormula(reading, true);
        String proposal = parser.parse(true, Grouping.EXPLICIT);
        if (parser.at == reading.length() && (continuation || parser.hasMath) && completeArithmetic(proposal)) {
            return proposal;
        }
        return hasCompoundScope(reading) ? CompoundFormula.read(reading, hasExplicitFractionScope(reading)) : null;
    }

    static final class GroupedMultiplierReading {
        final String formula;
        final boolean multiplication;

        GroupedMultiplierReading(String formula, boolean multiplication) {
            this.formula = formula;
            this.multiplication = multiplication;
        }
    }

    static GroupedMultiplierReading groupedMultiplierReading(String text, boolean bareOnly) {
        String reading = withoutFinalPeriod(text.trim());
        if (reading.length() > 160) return null;
        Matcher operator = GROUPED_MULTIPLIER_REVIEW.matcher(reading);
        if (!operator.find()) return null;
        String word = operator.group(1);
        if (bareOnly && (operator.group(2) != null || word.endsWith("以"))) return null;
        String trial = reading.substring(0, operator.start(1)) + "乘" + reading.substring(operator.end(1));
        if (operator.find()) return null;

        SpokenFormula parser = new SpokenFormula(trial, true);
        String formula = parser.parse(true, Grouping.EXPLICIT);
        if (parser.at != trial.length() || !completeArithmetic(formula) || !formula.contains("×(")) return null;
        return new GroupedMultiplierReading(formula, word.startsWith("乘"));
    }

    private static boolean simpleNamedScopes(String reading) {
        for (String side : SPELLED_EQUALITY.split(reading)) {
            Matcher groups = GROUP_SUFFIX.matcher(side);
            if (!groups.find()) continue;
            Matcher operators = OPERATOR.matcher(side).region(0, groups.start());
            if (groups.find() || operators.find() && operators.find()) return false;
        }
        return true;
    }

    private static boolean completeArithmetic(String formula) {
        if (formula == null) return false;
        return formula.indexOf('=') >= 0
            ? consistentArithmetic(formula) : new Arithmetic(formula).evaluate() != null;
    }

    private static boolean hasParallelGroups(String text) {
        for (String side : SPELLED_EQUALITY.split(text)) {
            Matcher groups = GROUP_SUFFIX.matcher(side);
            if (groups.find() && groups.find()) return true;
        }
        return false;
    }

    private static VoicePhraseHints.Change suggestCompoundFormula(String text) {
        return compoundFormula(text, false);
    }

    private static VoicePhraseHints.Change confirmCompoundNumbers(VoicePhraseHints.Change primary, String spoken) {
        VoicePhraseHints.Change alternate = suggestCompoundFormula(spoken);
        if (alternate == null) alternate = compoundFormula(spoken, true);
        if (alternate == null) return null;
        if (hasParallelGroups(primary.before)) {
            if (primary.spelling.equals(alternate.spelling)) return primary;
            return confirmHeardTens(primary, alternate, spoken, reading -> compoundFormula(reading, true),
                INSERTED_ONE, SPOKEN_TENS);
        }
        if (primary.spelling.equals(alternate.spelling)) {
            return confirmHeardHundreds(primary, alternate, FRACTION_INSERTED_ONE, SPOKEN_FRACTION_HUNDREDS);
        }
        return confirmHeardTens(primary, alternate, spoken, reading -> compoundFormula(reading, true),
            FRACTION_INSERTED_ONE, SPOKEN_FRACTION_TENS);
    }

    private static VoicePhraseHints.Change confirmBoundaryNumbers(VoicePhraseHints.Change primary, String spoken) {
        VoicePhraseHints.Change alternate = formulaBoundary(spoken);
        if (alternate == null) return null;
        if (primary.spelling.equals(alternate.spelling)) {
            return confirmHeardHundreds(primary, alternate, INSERTED_ONE, SPOKEN_HUNDREDS);
        }
        return confirmHeardTens(primary, alternate, spoken, SpokenFormula::formulaBoundary, INSERTED_ONE, SPOKEN_TENS);
    }

    private static VoicePhraseHints.Change confirmHeardHundreds(VoicePhraseHints.Change primary,
            VoicePhraseHints.Change alternate, Pattern digitsPattern, Pattern placeValue) {
        // Repeated Arabic digits are not independent evidence for their place value.
        Matcher digits = digitsPattern.matcher(primary.spelling);
        if (!digits.find()) return null;
        String suspect = digits.group();
        if (digits.find()) return null;
        Matcher spelled = placeValue.matcher(alternate.before);
        while (spelled.find()) {
            if (suspect.equals(number(spelled.group()))) return primary;
        }
        return null;
    }

    private static VoicePhraseHints.Change confirmHeardTens(VoicePhraseHints.Change primary,
            VoicePhraseHints.Change alternate, String spoken, Function<String, VoicePhraseHints.Change> parse,
            Pattern digitsPattern, Pattern placeValue) {
        // The complete formula must agree, with at most one spurious 1 in a spoken tens value.
        Matcher digits = digitsPattern.matcher(primary.spelling);
        while (digits.find()) {
            int extraOne = digits.start() + 1;
            String repaired = primary.spelling.substring(0, extraOne) + primary.spelling.substring(extraOne + 1);
            if (repaired.equals(alternate.spelling) && confirmsTensOperand(primary.spelling, alternate,
                    spoken, digits.group(), repaired.substring(digits.start(), digits.end() - 1), parse, placeValue)) {
                return new VoicePhraseHints.Change(primary.start, primary.end, primary.before, repaired);
            }
        }
        return null;
    }

    private static boolean confirmsTensOperand(String primary, VoicePhraseHints.Change alternate,
            String spoken, String originalNumber, String heardNumber, Function<String, VoicePhraseHints.Change> parse,
            Pattern placeValue) {
        Matcher tens = placeValue.matcher(spoken).region(alternate.start, alternate.end);
        while (tens.find()) {
            if (!number(tens.group()).equals(heardNumber)) continue;
            // Putting the suspect digit back must change the same operand, even with repeated values.
            String check = spoken.substring(0, tens.start()) + originalNumber + spoken.substring(tens.end());
            VoicePhraseHints.Change probe = parse.apply(check);
            if (probe != null && primary.equals(probe.spelling)) return true;
        }
        return false;
    }

    private static VoicePhraseHints.Change compoundFormula(String text, boolean needsNumberReview) {
        if (LITERAL_NOTE.matcher(text).find()) return null;
        if (!hasCompoundScope(text) && (needsNumberReview || !GROUP_SUFFIX.matcher(text).find())) return null;
        Matcher heading = HEADING.matcher(text);
        boolean labeled = heading.find();
        ExpressionSpan span = numberReviewSpan(text, labeled);
        if (span == null || span.needsBoundaryConfirmation) return null;
        String body = span.in(text).trim();
        if (body.isEmpty() || body.length() > 160) return null;
        boolean compoundScope = hasCompoundScope(body);
        if (!compoundScope && (needsNumberReview || !GROUP_SUFFIX.matcher(body).find())) return null;
        int end = body.length();
        if ("。.．".indexOf(body.charAt(end - 1)) >= 0) end--;
        String reading = body.substring(0, end);
        boolean equation = SPELLED_EQUALITY.matcher(reading).find();
        boolean parallelGroups = hasParallelGroups(reading);
        boolean fractionPlaceValue = !equation && !parallelGroups && GROUP_SUFFIX.matcher(reading).find()
            && FRACTION_PLACE_VALUE.matcher(reading).find();
        boolean uncertainNumber = !equation && (fractionPlaceValue || parallelGroups && INSERTED_ONE.matcher(reading).find());
        if (uncertainNumber != needsNumberReview) return null;
        String existing = formatExpression(body);
        // A true equality can still have lost the boundaries of separately named groups.
        boolean existingIsConsistent = consistentArithmetic(existing);
        if ((!equation && !existing.equals(body))
                || existingIsConsistent && !parallelGroups) return null;
        String proposal = compoundScope
            ? CompoundFormula.read(reading, !existingIsConsistent && hasExplicitFractionScope(reading)) : null;
        if (proposal == null && (!needsNumberReview || fractionPlaceValue) && existing.equals(body)) {
            proposal = namedOperandReading(reading);
            if (proposal == null && equation) proposal = checkedSumMultiplier(reading);
        }
        if (fractionPlaceValue && proposal != null) {
            Matcher digits = FRACTION_INSERTED_ONE.matcher(proposal);
            if (!digits.find() || digits.find()) return null;
        }
        if (proposal == null || proposal.equals(existing)) return null;
        if (labeled && heading.end() < span.start) {
            int start = heading.end();
            return new VoicePhraseHints.Change(start, span.end, text.substring(start, span.end),
                " " + proposal + span.comma);
        }
        return span.replacement(text, proposal, labeled);
    }

    private static String namedOperandReading(String reading) {
        SpokenFormula parser = new SpokenFormula(reading);
        String formula = parser.parse(true, Grouping.NAMED_OPERAND);
        if (formula == null || parser.at != reading.length() || parser.hasUnits) return null;
        // Keep the result a suggestion. For a numeric equation, the values must also agree.
        if (!parser.hasVariable) return completeArithmetic(formula) ? formula : null;
        int equals = formula.indexOf('=');
        if (equals < 0 || EXACT_DECIMAL.matcher(formula.substring(0, equals)).matches()
                || EXACT_DECIMAL.matcher(formula.substring(equals + 1)).matches()) return null;
        return formula;
    }

    private static String checkedSumMultiplier(String reading) {
        Matcher group = GROUP_SUFFIX.matcher(reading);
        if (!group.find() || !group.group(1).equals("和")) return null;
        int sumEnd = group.start();
        int suffixEnd = group.end();
        if (group.find()) return null;
        Matcher equality = SPELLED_EQUALITY.matcher(reading);
        if (!equality.find()) return null;
        int equalsStart = equality.start();
        int equalsEnd = equality.end();
        if (equality.find() || sumEnd < equalsEnd && suffixEnd > equalsStart) return null;

        // A named sum of products can be a full operand when the equation verifies its scope.
        int sideStart = suffixEnd <= equalsStart ? 0 : equalsEnd;
        int sideEnd = suffixEnd <= equalsStart ? equalsStart : reading.length();
        Matcher operator = OPERATOR.matcher(reading).region(suffixEnd, sideEnd);
        if (!operator.lookingAt() || operatorSymbol(operator) != '×') return null;
        String sum = reading.substring(sideStart, sumEnd).trim();
        String plain = formatExpression(sum);
        if (plain.indexOf('+') < 0 || plain.indexOf('×') < 0) return null;
        String bracketed = reading.substring(0, sideStart) + "左括号" + sum + "右括号" + reading.substring(suffixEnd);
        String proposal = formatExpression(bracketed);
        return consistentArithmetic(proposal) ? proposal : null;
    }

    private static boolean hasCompoundScope(String text) {
        return hasExplicitFractionScope(text) || hasParallelGroups(text) || SPELLED_EQUALITY.matcher(text).find()
            && (FRACTION_BAR.matcher(text).find() || NEXT_OPERATION.matcher(text).find());
    }

    private static boolean hasExplicitFractionScope(String text) {
        return WHOLE_DIVISION.matcher(text).find() || (FRACTION_BAR.matcher(text).find()
            && (GROUP_SUFFIX.matcher(text).find() || OPEN.matcher(text).find()));
    }

    private static VoicePhraseHints.Change suggestMixedFraction(String text) {
        if (!MISHEARD_MIXED_FRACTION.matcher(text).find() || LITERAL_NOTE.matcher(text).find()) return null;
        boolean labeled = HEADING.matcher(text).find();
        ExpressionSpan span = numberReviewSpan(text, labeled);
        if (span == null || span.needsBoundaryConfirmation) return null;
        String body = span.in(text).trim();
        if (body.length() > 160 || !labeled && !OPERATOR.matcher(body).find()
                || !formatExpression(body).equals(body)) return null;
        String spoken = MISHEARD_MIXED_FRACTION.matcher(body).replaceAll("$1又$2");
        if (spoken.equals(body)) return null;
        String formula = formatExpression(spoken);
        if (formula.equals(spoken)) {
            formula = formatExpression(spoken, true);
            if (formula.equals(spoken) || !consistentArithmetic(formula)) return null;
        }
        return span.replacement(text, formula, labeled);
    }

    private static GroupedMultiplication groupedMultiplication(String text) {
        if (text.length() > 160) return null;
        Matcher multiply = GROUPED_MULTIPLY_HOMOPHONE.matcher(text);
        if (!multiply.find()) return null;
        int start = multiply.start();
        int end = multiply.end();
        if (multiply.find()) return null;
        String spelling = "乘";

        Matcher close = CLOSE_HOMOPHONE.matcher(text);
        if (close.find()) {
            int bracket = close.start();
            if (bracket < end || close.find()) return null;
            spelling += text.substring(end, bracket) + "右";
            end = bracket + 1;
        }
        String original = text.trim();
        if (!formatExpression(original).equals(original)) return null;
        String trial = (text.substring(0, start) + spelling + text.substring(end)).trim();
        String formatted = formatExpression(trial);
        if (formatted.equals(trial) || !formatted.contains("×(") || !COMPARISON.matcher(formatted).find()) return null;
        return new GroupedMultiplication(
            new VoicePhraseHints.Change(start, end, text.substring(start, end), spelling), formatted);
    }

    private static final class GroupedMultiplication {
        final VoicePhraseHints.Change correction;
        final String rendered;

        GroupedMultiplication(VoicePhraseHints.Change correction, String rendered) {
            this.correction = correction;
            this.rendered = rendered;
        }

        boolean needsNumberReview() {
            return SHORTENED_TEN.matcher(rendered).find();
        }

        String confirm(String spoken) {
            String reading = formatExpression(spoken);
            if (reading.equals(spoken)) {
                GroupedMultiplication grouped = groupedMultiplication(spoken);
                if (grouped == null) return null;
                reading = grouped.rendered;
            }
            if (reading.equals(rendered)) return reading;
            // SenseVoice can shorten spoken ten to 1. The second reading must
            // confirm every other term and operator before proposing that change.
            Matcher number = SHORTENED_TEN.matcher(rendered);
            while (number.find()) {
                if (reading.equals(rendered.substring(0, number.start()) + "10" + rendered.substring(number.end()))) {
                    return reading;
                }
            }
            return null;
        }
    }

    private static VoicePhraseHints.Change suggestMisheardOperator(String text) {
        Matcher operator = MISHEARD_OPERATOR.matcher(text);
        if (!operator.find()) return null;
        ExpressionSpan span = singleLabeledExpression(text);
        if (span == null || !operator.region(span.start, span.end).find()) return null;
        String reading = span.in(text);
        if (!formatExpression(reading).equals(reading)) return null;
        VoicePhraseHints.Change change = operatorCorrection(operator);
        if (operator.find()) return null;
        String equation = checkedReading(span.replacing(text, change), Equality.TRUE);
        if (equation == null) return null;
        return span.needsBoundaryConfirmation ? span.replacement(text, equation, true) : change;
    }

    private static VoicePhraseHints.Change suggestPoweredMultiplication(String text) {
        if (text.length() > 160 || LITERAL_NOTE.matcher(text).find()) return null;
        boolean labeled = HEADING.matcher(text).find();
        ExpressionSpan span = numberReviewSpan(text, labeled);
        if (span == null || span.needsBoundaryConfirmation) return null;
        String body = span.in(text);
        Matcher product = MISHEARD_POWER_MULTIPLICATION.matcher(body);
        if (!product.find() || !SPELLED_EQUALITY.matcher(body).find()
                || consistentArithmetic(reviewEquation(body))) return null;
        String corrected = product.replaceAll("次方乘");
        String equation = reviewEquation(corrected);
        if (consistentArithmetic(equation)) return span.replacement(text, equation, labeled);
        if (!NEXT_OPERATION.matcher(corrected).find()) return null;
        // The compound reader verifies every side of an equality before returning it.
        String chained = CompoundFormula.read(withoutFinalPeriod(corrected.trim()), false);
        return chained == null ? null : span.replacement(text, chained, labeled);
    }

    private static VoicePhraseHints.Change suggestJoinedFormula(String text) {
        ExpressionSpan span = singleLabeledExpression(text);
        if (span == null || !span.needsBoundaryConfirmation) return null;
        String equation = checkedReading(span.in(text), Equality.TRUE);
        return equation == null ? null : span.replacement(text, equation, true);
    }

    private static VoicePhraseHints.Change operatorCorrection(Matcher operator) {
        return new VoicePhraseHints.Change(operator.start(), operator.end(), operator.group(),
            operator.group(1) != null ? "乘以" : operator.group(2) + "以");
    }

    private static VoicePhraseHints.Change suggestMisheardHeading(String text) {
        Matcher heading = MISHEARD_HEADING.matcher(text);
        if (!heading.find() || LITERAL_NOTE.matcher(text).find()) return null;
        Matcher boundary = NOTE_BOUNDARY.matcher(text);
        VoicePhraseHints.Change suggested = null;
        do {
            int start = heading.start();
            int body = heading.end();
            int boundaryEnd = noteEnd(text, boundary, body);
            int end = followupStart(text, body, boundaryEnd);
            // 方程式 is also a literal label handled by the ordinary formatter.
            if (end - start > 160 || heading.group(1).equals("方程") && text.charAt(body - 1) == '式') continue;
            String corrected = formatExpression(text.substring(body, end).trim());
            if (checkEquality(corrected) != Equality.TRUE) continue;
            if (heading.group(2) != null) {
                String heard = formatExpression(text.substring(heading.start(2), end));
                if (checkEquality(heard) != Equality.FALSE) continue;
            }
            if (suggested != null) return null;
            String replacement = heading.group(1) + "是 " + corrected + (end < boundaryEnd ? "，" : "");
            suggested = new VoicePhraseHints.Change(start, end, text.substring(start, end), replacement);
        } while (heading.find());
        return suggested;
    }

    private static VoicePhraseHints.Change suggestMisheardScale(String text) {
        Matcher suspect = MISHEARD_SCALE.matcher(text);
        if (!suspect.find() || LITERAL_NOTE.matcher(text).find()) return null;
        ExpressionSpan span = singleLabeledExpression(text);
        if (span == null) span = new ExpressionSpan(0, text.length(), "", false);
        if (checkEquality(formatExpression(span.in(text).trim())) != Equality.FALSE) return null;
        suspect.region(span.start, span.end);
        if (!suspect.find()) return null;
        int start = suspect.start();
        int end = suspect.end();
        String heard = suspect.group();
        List<String> readings = suspect.group(1) == null ? List.of("十一") : List.of("一", "十一");
        if (suspect.find()) return null;
        VoicePhraseHints.Change correction = null;
        for (String reading : readings) {
            VoicePhraseHints.Change candidate = new VoicePhraseHints.Change(start, end, heard, reading);
            String equation = checkedReading(span.replacing(text, candidate).trim(), Equality.TRUE);
            if (equation == null) continue;
            if (correction != null) return null;
            correction = span.needsBoundaryConfirmation ? span.replacement(text, equation, true) : candidate;
        }
        return correction;
    }

    private enum Equality { TRUE, FALSE, UNSUPPORTED }

    private static Equality checkEquality(String expression) {
        Matcher match = REVIEW_EQUALITY.matcher(expression);
        if (!match.matches()) return Equality.UNSUPPORTED;
        BigDecimal left = reviewValue(match.group(1));
        String power = match.group(2);
        if (power != null) left = left.pow("²³⁴".indexOf(power) + 2);
        BigDecimal numerator = left;
        BigDecimal denominator = BigDecimal.ONE;
        String operator = match.group(3);
        if (operator != null) {
            BigDecimal term = reviewValue(match.group(4));
            BigDecimal divisor = reviewValue(match.group(5));
            if (divisor.signum() == 0 || operator.equals("÷") && term.signum() == 0) return Equality.UNSUPPORTED;
            switch (operator) {
                case "+":
                    numerator = left.multiply(divisor).add(term);
                    break;
                case "−":
                    numerator = left.multiply(divisor).subtract(term);
                    break;
                case "×":
                    numerator = left.multiply(term);
                    break;
                case "÷":
                    numerator = left.multiply(divisor);
                    break;
                default:
                    throw new IllegalStateException("Unexpected operator");
            }
            denominator = operator.equals("÷") ? term : divisor;
        }
        BigDecimal right = reviewValue(match.group(6));
        BigDecimal rightDivisor = reviewValue(match.group(7));
        if (rightDivisor.signum() == 0) return Equality.UNSUPPORTED;
        // Cross-multiply without rounding fractions or decimals.
        return numerator.multiply(rightDivisor).compareTo(right.multiply(denominator)) == 0
            ? Equality.TRUE : Equality.FALSE;
    }

    private static BigDecimal reviewValue(String value) {
        return value == null ? BigDecimal.ONE : new BigDecimal(value.replace('−', '-'));
    }

    private static boolean consistentArithmetic(String formula) {
        Matcher heading = HEADING.matcher(formula);
        String body = heading.lookingAt() ? formula.substring(heading.end()).trim() : formula;
        String[] sides = body.split("=", -1);
        if (sides.length < 2) return false;
        ExactValue first = new Arithmetic(sides[0]).evaluate();
        if (first == null) return false;
        for (int i = 1; i < sides.length; i++) {
            ExactValue next = new Arithmetic(sides[i]).evaluate();
            if (next == null || !first.sameValue(next)) return false;
        }
        return true;
    }

    private static final class ExactValue {
        private static final int MAX_POWER_DIGITS = 4096;

        final BigDecimal numerator;
        final BigDecimal denominator;

        ExactValue(BigDecimal numerator, BigDecimal denominator) {
            this.numerator = numerator;
            this.denominator = denominator;
        }

        boolean sameValue(ExactValue other) {
            return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator)) == 0;
        }

        ExactValue power(int exponent, boolean reciprocal) {
            if (numerator.signum() == 0 && (reciprocal || exponent == 0)) return null;
            if (exponent == 0) return new ExactValue(BigDecimal.ONE, BigDecimal.ONE);
            // Bound both components before allocating a potentially very large power.
            int size = Math.max(Math.max(numerator.precision(), numerator.scale()),
                Math.max(denominator.precision(), denominator.scale()));
            if (size > MAX_POWER_DIGITS / exponent) return null;
            BigDecimal poweredNumerator = numerator.pow(exponent);
            BigDecimal poweredDenominator = denominator.pow(exponent);
            return reciprocal ? new ExactValue(poweredDenominator, poweredNumerator)
                : new ExactValue(poweredNumerator, poweredDenominator);
        }

        ExactValue apply(char operator, ExactValue right) {
            switch (operator) {
                case '+':
                case '−':
                    BigDecimal leftNumerator = numerator.multiply(right.denominator);
                    BigDecimal rightNumerator = right.numerator.multiply(denominator);
                    return new ExactValue(operator == '+' ? leftNumerator.add(rightNumerator)
                        : leftNumerator.subtract(rightNumerator), denominator.multiply(right.denominator));
                case '×':
                    return new ExactValue(numerator.multiply(right.numerator), denominator.multiply(right.denominator));
                case '÷':
                case '/':
                    if (right.numerator.signum() == 0) return null;
                    return new ExactValue(numerator.multiply(right.denominator), denominator.multiply(right.numerator));
                default:
                    throw new IllegalArgumentException("Expected an arithmetic operator");
            }
        }
    }

    /** Checks the spoken result with exact fractions before suggesting a bracket placement. */
    private static final class Arithmetic {
        final String formula;
        final Matcher decimal;
        int at;

        Arithmetic(String formula) {
            this.formula = formula;
            this.decimal = EXACT_DECIMAL.matcher(formula);
        }

        ExactValue evaluate() {
            ExactValue value = expression(1);
            return at == formula.length() ? value : null;
        }

        private ExactValue expression(int minimumPrecedence) {
            ExactValue value = operand();
            while (value != null && at < formula.length()) {
                char operator = formula.charAt(at);
                int precedence = "+−".indexOf(operator) >= 0 ? 1 : "×÷/".indexOf(operator) >= 0 ? 2 : 0;
                if (precedence < minimumPrecedence) break;
                at++;
                ExactValue right = expression(precedence + 1);
                if (right == null) return null;
                value = value.apply(operator, right);
            }
            return value;
        }

        private ExactValue operand() {
            boolean negative = take('−');
            ExactValue value;
            if (take('(')) {
                value = expression(1);
                if (value == null || !take(')')) return null;
            } else {
                if (!decimal.region(at, formula.length()).lookingAt()) return null;
                at = decimal.end();
                value = new ExactValue(new BigDecimal(decimal.group()), BigDecimal.ONE);
            }
            value = power(value);
            // Apply the leading minus after the power. A parenthesized sign is part of the base.
            if (value == null || !negative) return value;
            return new ExactValue(value.numerator.negate(), value.denominator);
        }

        private ExactValue power(ExactValue base) {
            boolean reciprocal = take('⁻');
            int exponent = 0;
            int digits = 0;
            while (at < formula.length()) {
                int digit = SUPERSCRIPTS.indexOf(formula.charAt(at));
                if (digit < 0) break;
                if (++digits > 2) return null;
                exponent = 10 * exponent + digit;
                at++;
            }
            if (digits == 0) return reciprocal ? null : base;
            return base.power(exponent, reciprocal);
        }

        private boolean take(char token) {
            if (at == formula.length() || formula.charAt(at) != token) return false;
            at++;
            return true;
        }
    }

    /** Resolves spoken fraction bars and named groups without changing any operand. */
    private static final class CompoundFormula {
        private static final int MAX_TOKENS = 96;
        private static final int MAX_ALTERNATIVES = 48;
        private static final int MAX_COMBINATIONS = 12000;

        private final List<String> tokens;
        private final boolean equation;
        private final boolean allowWideFractions;
        private final Map<Integer, List<Term>> ranges = new HashMap<>();
        private int combinations;
        private boolean limitReached;

        private CompoundFormula(List<String> tokens, boolean equation, boolean allowWideFractions) {
            this.tokens = tokens;
            this.equation = equation;
            this.allowWideFractions = allowWideFractions;
        }

        static String read(String spoken, boolean hasExplicitFractionScope) {
            if (!SPELLED_EQUALITY.matcher(spoken).find() && hasParallelGroups(spoken)) {
                String scoped = parallelGroups(spoken);
                if (scoped == null) scoped = sumOfNamedFractions(spoken);
                if (scoped != null && new Arithmetic(scoped).evaluate() != null) return scoped;
            }
            List<String> tokens = tokenize(spoken);
            if (tokens == null) return null;
            boolean equation = tokens.contains("=");
            if (!equation && !tokens.contains("(") && !tokens.contains("|")
                    && tokens.stream().filter("/"::equals).count() > 1) return null;
            String preferred = read(tokens, equation, false);
            if (preferred != null || !equation || !hasExplicitFractionScope) return preferred;
            return read(tokens, true, true);
        }

        // Each operand is a complete named group, with the connector immediately after the first group.
        private static String parallelGroups(String spoken) {
            Matcher groups = GROUP_SUFFIX.matcher(spoken);
            if (!groups.find()) return null;
            int firstEnd = groups.end();
            if (!groups.find() || groups.end() != spoken.length()) return null;

            SpokenFormula lexer = new SpokenFormula(spoken);
            lexer.at = firstEnd;
            boolean fraction = lexer.take(FRACTION_BAR) != null;
            char operator = '/';
            if (!fraction) {
                Matcher join = lexer.take(OPERATOR);
                if (join == null) return null;
                operator = operatorSymbol(join);
                if (operator != '×' && operator != '÷') return null;
            }
            String left = namedGroup(spoken.substring(0, firstEnd));
            String right = namedGroup(spoken.substring(lexer.at));
            if (left == null || right == null) return null;
            return fraction ? right + "/" + left : left + operator + right;
        }

        // Unparenthesized 加 or 减 starts another fraction only if its denominator is also named.
        private static String sumOfNamedFractions(String spoken) {
            SpokenFormula lexer = new SpokenFormula(spoken);
            Matcher groups = GROUP_SUFFIX.matcher(spoken);
            StringBuilder result = new StringBuilder();
            while (groups.find(lexer.at)) {
                String denominator = namedGroup(spoken.substring(lexer.at, groups.end()));
                lexer.at = groups.end();
                if (denominator == null || lexer.take(FRACTION_BAR) == null) return null;
                Operand numerator = lexer.operand();
                if (numerator == null || !EXACT_DECIMAL.matcher(numerator.text).matches()) return null;
                result.append(numerator.text).append('/').append(denominator);

                Matcher join = lexer.take(OPERATOR);
                if (join == null) return lexer.at == spoken.length() ? result.toString() : null;
                char operator = operatorSymbol(join);
                if (operator != '+' && operator != '−') return null;
                result.append(operator);
            }
            return null;
        }

        private static String namedGroup(String spoken) {
            String formula = formatExpression(spoken.trim());
            return formula.startsWith("(") && formula.endsWith(")") ? formula : null;
        }

        private static String read(List<String> tokens, boolean equation, boolean allowWideFractions) {
            List<List<Reading>> sides = new ArrayList<>();
            int start = 0;
            for (int i = 0; i <= tokens.size(); i++) {
                if (i < tokens.size() && !tokens.get(i).equals("=")) continue;
                CompoundFormula side = new CompoundFormula(tokens.subList(start, i), equation, allowWideFractions);
                List<Reading> values = side.values();
                if (values.isEmpty()) return null;
                sides.add(values);
                start = i + 1;
            }
            if (!equation) return sides.get(0).size() == 1 ? sides.get(0).get(0).term.text : null;
            return uniqueEquation(sides);
        }

        private static List<String> tokenize(String spoken) {
            SpokenFormula lexer = new SpokenFormula(spoken);
            List<String> tokens = new ArrayList<>();
            boolean expectsOperand = true;
            while (lexer.at < spoken.length() && tokens.size() < MAX_TOKENS) {
                if (expectsOperand) {
                    if (lexer.take(OPEN) != null) {
                        tokens.add("(");
                        continue;
                    }
                    Operand operand = lexer.operand(false);
                    if (operand == null || lexer.hasUnits || lexer.hasVariable) return null;
                    tokens.add(operand.text);
                    expectsOperand = false;
                    continue;
                }
                Matcher suffix = lexer.take(GROUP_SUFFIX);
                if (suffix != null) {
                    tokens.add(suffix.group(1));
                } else if (lexer.take(CLOSE) != null) {
                    tokens.add(")");
                } else if (lexer.take(FRACTION_BAR) != null) {
                    tokens.add("/");
                    expectsOperand = true;
                } else if (lexer.take(WHOLE_DIVISION) != null) {
                    tokens.add("|");
                    expectsOperand = true;
                } else {
                    // The final matcher may have consumed trailing whitespace.
                    if (lexer.at == spoken.length()) break;
                    boolean next = lexer.take(NEXT_OPERATION) != null;
                    Matcher spokenOperator = lexer.take(OPERATOR);
                    if (spokenOperator == null) return null;
                    char operator = operatorSymbol(spokenOperator);
                    if ("+−×÷=".indexOf(operator) < 0 || next && operator == '=') return null;
                    tokens.add(next ? "再" + operator : String.valueOf(operator));
                    expectsOperand = true;
                }
            }
            return lexer.at == spoken.length() && !expectsOperand ? tokens : null;
        }

        private List<Reading> values() {
            List<Term> terms = terms(0, tokens.size());
            if (limitReached) return List.of();
            Map<String, Term> renderings = new LinkedHashMap<>();
            for (Term term : terms) add(renderings, term.text, term);
            List<Reading> values = new ArrayList<>();
            for (Term term : renderings.values()) {
                ExactValue value = new Arithmetic(term.text).evaluate();
                if (value != null) values.add(new Reading(term, value));
            }
            return values;
        }

        private static String uniqueEquation(List<List<Reading>> sides) {
            String result = null;
            int best = -1;
            boolean tied = false;
            for (Reading first : sides.get(0)) {
                List<String> reading = new ArrayList<>();
                reading.add(first.term.text);
                int cues = first.term.scopeCues;
                boolean ambiguous = false;
                for (List<Reading> side : sides.subList(1, sides.size())) {
                    Reading matching = null;
                    boolean sideTied = false;
                    for (Reading choice : side) {
                        if (!first.value.sameValue(choice.value)) continue;
                        if (matching == null || choice.term.scopeCues > matching.term.scopeCues) {
                            matching = choice;
                            sideTied = false;
                        } else if (choice.term.scopeCues == matching.term.scopeCues) {
                            sideTied = true;
                        }
                    }
                    if (matching == null) break;
                    reading.add(matching.term.text);
                    cues += matching.term.scopeCues;
                    ambiguous |= sideTied;
                }
                if (reading.size() != sides.size()) continue;
                if (cues > best) {
                    best = cues;
                    result = String.join("=", reading);
                    tied = ambiguous;
                } else if (cues == best) {
                    tied = true;
                }
            }
            return tied ? null : result;
        }

        private List<Term> terms(int from, int to) {
            if (from >= to || limitReached) return List.of();
            int key = from * (tokens.size() + 1) + to;
            List<Term> cached = ranges.get(key);
            if (cached != null) return cached;
            Map<String, Term> alternatives = new LinkedHashMap<>();
            String first = tokens.get(from);
            String last = tokens.get(to - 1);
            if (from + 1 == to) {
                // Only an operand token may become a leaf.
                if (!first.startsWith("再") && "+−×÷/|()".indexOf(first) < 0 && GROUP_SUFFIXES.indexOf(first) < 0) {
                    char operator = first.indexOf('/') >= 0 && !first.startsWith("(") ? '/' : 0;
                    add(alternatives, new Term(first, operator, false, false, false, null, 0));
                }
            } else {
                if (first.equals("(") && last.equals(")")) {
                    for (Term inside : terms(from + 1, to - 1)) {
                        add(alternatives, inside.closed(false));
                    }
                }
                int suffix = GROUP_SUFFIXES.indexOf(last);
                if (suffix >= 0) {
                    for (Term inside : terms(from, to - 1)) {
                        if (!inside.openStep && inside.operator == GROUP_OPERATORS.charAt(suffix)) {
                            add(alternatives, inside.closed(true));
                        }
                    }
                }
                combine(from, to, alternatives);
            }
            List<Term> result = List.copyOf(alternatives.values());
            ranges.put(key, result);
            return result;
        }

        private void combine(int from, int to, Map<String, Term> alternatives) {
            for (int i = from + 1; i < to - 1 && !limitReached; i++) {
                String token = tokens.get(i);
                boolean next = token.startsWith("再");
                char operator = token.charAt(next ? 1 : 0);
                if ((!next && token.length() != 1) || "+−×÷/|".indexOf(operator) < 0) continue;
                List<Term> left = terms(from, i);
                if (left.isEmpty()) continue;
                List<Term> right = terms(i + 1, to);
                for (Term a : left) {
                    for (Term b : right) {
                        if (++combinations > MAX_COMBINATIONS) {
                            limitReached = true;
                            return;
                        }
                        Term joined = join(a, operator, b, next);
                        if (joined != null) add(alternatives, joined);
                        if (alternatives.size() > MAX_ALTERNATIVES) {
                            limitReached = true;
                            return;
                        }
                    }
                }
            }
        }

        private static void add(Map<String, Term> alternatives, Term candidate) {
            add(alternatives, (candidate.grouped ? "G" : "U") + candidate.text, candidate);
        }

        private static void add(Map<String, Term> alternatives, String key, Term candidate) {
            Term previous = alternatives.get(key);
            if (previous == null || candidate.scopeCues > previous.scopeCues) {
                alternatives.put(key, candidate);
            }
        }

        private Term join(Term left, char operator, Term right, boolean next) {
            int cues = left.scopeCues + right.scopeCues;
            boolean openStep = next || left.openStep || right.openStep;
            boolean containsNamedGroup = left.containsNamedGroup || right.containsNamedGroup;
            if (operator == '/') {
                if (!equation && !(left.bounded() && right.bounded())) return null;
                if (!allowWideFractions && !(left.fractionPart() && right.fractionPart())) return null;
                // Each explicit group anchors that side of the fraction bar. A repeated
                // ending factor is also evidence of scaling the numerator and denominator.
                if (left.grouped) cues += 2;
                if (right.grouped) cues += 2;
                if (left.productFactor != null && left.productFactor.equals(right.productFactor)) cues++;
                return new Term(right.factor() + "/" + left.factor(), '/', false,
                    openStep, containsNamedGroup, null, cues);
            }
            if (operator == '|') {
                return new Term(left.factor() + "÷" + right.factor(), '|', false,
                    openStep, containsNamedGroup, null, cues);
            }
            int precedence = precedence(operator);
            if (left.binding() < precedence || right.binding() <= precedence) return null;
            // A named operand attaches directly, and 再 marks the start of the next one.
            if (left.grouped) cues++;
            if (right.grouped) cues += next ? 2 : 1;
            if (left.grouped && right.grouped) cues++;
            String factor = operator == '×' && !openStep && !left.grouped && right.operator == 0
                && !right.grouped && (left.operator == 0 || left.productFactor != null) ? right.text : null;
            return new Term(left.render(precedence, false) + operator + right.render(precedence, true),
                operator, false, openStep, containsNamedGroup, factor, cues);
        }

        private static int precedence(char operator) {
            if (operator == '|') return 0;
            if (operator == '+' || operator == '−') return 1;
            return operator == 0 ? 4 : 2;
        }

        private static final class Reading {
            final Term term;
            final ExactValue value;

            Reading(Term term, ExactValue value) {
                this.term = term;
                this.value = value;
            }
        }

        private static final class Term {
            final String text;
            final char operator;
            final boolean grouped;
            final boolean openStep;
            final boolean containsNamedGroup;
            final String productFactor;
            final int scopeCues;

            Term(String text, char operator, boolean grouped, boolean openStep, boolean containsNamedGroup,
                    String productFactor, int scopeCues) {
                this.text = text;
                this.operator = operator;
                this.grouped = grouped;
                this.openStep = openStep;
                this.containsNamedGroup = containsNamedGroup;
                this.productFactor = productFactor;
                this.scopeCues = scopeCues;
            }

            Term closed(boolean named) {
                // Prefer a named clause that does not absorb an earlier named clause.
                int cues = named && !containsNamedGroup ? scopeCues + 1 : scopeCues;
                return new Term(text, operator, true, false, named || containsNamedGroup, null, cues);
            }

            boolean bounded() {
                return grouped || operator == 0;
            }

            boolean fractionPart() {
                return bounded() || productFactor != null;
            }

            int binding() {
                return grouped || operator == '/' ? 4 : precedence(operator);
            }

            String factor() {
                return operator != 0 || text.startsWith("−") ? "(" + text + ")" : text;
            }

            String render(int parent, boolean right) {
                int own = precedence(operator);
                return grouped || own < parent || (right && (own == parent || text.startsWith("−")))
                    ? "(" + text + ")" : text;
            }
        }
    }

    private static VoicePhraseHints.Change suggestClosingBracket(String text) {
        Matcher mistaken = CLOSE_HOMOPHONE.matcher(text);
        if (!mistaken.find()) return null;
        int start = mistaken.start();
        int end = mistaken.end();
        String spoken = mistaken.group();
        if (mistaken.find()) return null;
        return new VoicePhraseHints.Change(start, end, spoken, "右" + spoken.substring(1));
    }

    private static VoicePhraseHints.Change suggestEnglishBracket(String text) {
        Matcher mistaken = ENGLISH_BRACKET_TYPO.matcher(text);
        if (!mistaken.find()) return null;
        int start = mistaken.start(1);
        int end = mistaken.end(1);
        if (mistaken.find()) return null;
        return new VoicePhraseHints.Change(start, end, text.substring(start, end), "parenthesis");
    }

    private static VoicePhraseHints.Change suggestIndexedLetter(String text) {
        Matcher mistaken = INDEXED_B_HOMOPHONE.matcher(text);
        if (!mistaken.find() || !INDEXED_LETTER.matcher(text).find()) return null;
        // Keep the narrower range for a guessed letter after expanding explicit scripts.
        String index = renderIndex(mistaken.group(1));
        if (index == null || index.replace("₋", "").length() > 2) return null;
        int start = mistaken.start();
        int end = mistaken.end();
        String spoken = mistaken.group();
        if (mistaken.find()) return null;
        String letter = Character.isUpperCase(spoken.charAt(0)) ? "B" : "b";
        return new VoicePhraseHints.Change(start, end, spoken, letter);
    }

    private static VoicePhraseHints.Change suggestLetterScript(String text) {
        Matcher mistaken = MISHEARD_LOWERCASE.matcher(text);
        if (mistaken.find()) {
            int start = mistaken.start();
            int end = mistaken.end();
            if (mistaken.find()) return null;
            String trial = text.substring(0, start) + "lowercase" + text.substring(end);
            if (SINGLE_LETTER_SCRIPT.matcher(formatExpression(trial.trim())).matches()) {
                return new VoicePhraseHints.Change(start, end, text.substring(start, end), "lowercase");
            }
            return null;
        }

        // An unqualified capital may be an ASR capitalization or an intentional variable.
        // Offer a lowercase reading only for an otherwise unrecognized, single scripted term.
        Matcher letters = SPOKEN_CASE_OR_CAPITAL.matcher(text);
        StringBuilder alternate = null;
        int start = -1;
        int end = -1;
        int count = 0;
        while (letters.find()) {
            if (letters.group(1) == null) continue;
            if (++count > 2) return null;
            if (alternate == null) {
                alternate = new StringBuilder(text);
                start = letters.start(1);
            }
            alternate.setCharAt(letters.start(1), Character.toLowerCase(text.charAt(letters.start(1))));
            end = letters.end(1);
        }
        if (alternate == null || !SINGLE_LETTER_SCRIPT.matcher(formatExpression(alternate.toString().trim())).matches()) {
            return null;
        }
        String original = text.trim();
        return formatExpression(original).equals(original)
            ? new VoicePhraseHints.Change(start, end, text.substring(start, end), alternate.substring(start, end))
            : null;
    }

    private static VoicePhraseHints.Change suggestCoefficientCase(String text) {
        Matcher terms = COEFFICIENT_TERM.matcher(text);
        StringBuilder reading = null;
        LinkedHashSet<Character> capitals = new LinkedHashSet<>();
        int start = -1;
        int end = -1;
        while (terms.find()) {
            String letter = terms.group("bare");
            if (letter == null || !Character.isUpperCase(letter.charAt(0))) continue;
            int position = terms.start("bare");
            if (reading == null) {
                reading = new StringBuilder(text);
                start = position;
            }
            char capital = letter.charAt(0);
            capitals.add(capital);
            reading.setCharAt(position, Character.toLowerCase(capital));
            end = position + 1;
        }
        if (reading == null) return null;
        String original = text.trim();
        String literal = formatExpression(original);
        if (original.equals(literal)) return null;
        String revised = reading.toString().trim();
        String proposed = formatExpression(revised);
        if (revised.equals(proposed)) return null;

        // Keep distinct variables apart and require a consistent change throughout the formula.
        String expected = literal;
        for (char capital : capitals) {
            char lowercase = Character.toLowerCase(capital);
            if (literal.indexOf(lowercase) >= 0) return null;
            expected = expected.replace(capital, lowercase);
        }
        return proposed.equals(expected)
            ? new VoicePhraseHints.Change(start, end, text.substring(start, end), reading.substring(start, end))
            : null;
    }

    private static String latinCase(String letter, String cue) {
        if (cue == null) return letter;
        return LOWERCASE_LABEL.matcher(cue).matches() ? letter.toLowerCase(Locale.ROOT) : letter.toUpperCase(Locale.ROOT);
    }

    private static String coefficientLetter(Matcher term) {
        String named = term.group("named");
        return named == null ? term.group("bare") : latinCase(named, term.group("caseCue"));
    }

    private static String fractionComponent(String input) {
        Matcher atom = ATOM.matcher(input);
        if (atom.matches() && atom.group(3) != null) return latinCase(atom.group(3), atom.group(2));
        return number(input);
    }

    private static final class Operand {
        final String text;
        final boolean fraction;
        final boolean implicitProduct;
        final boolean fractionalCoefficient;

        Operand(String text, boolean fraction, boolean implicitProduct, boolean fractionalCoefficient) {
            this.text = text;
            this.fraction = fraction;
            this.implicitProduct = implicitProduct;
            this.fractionalCoefficient = fractionalCoefficient;
        }

        String after(char operator) {
            boolean arithmetic = "+−×÷".indexOf(operator) >= 0;
            boolean multiplyOrDivide = operator == '×' || operator == '÷';
            return (arithmetic && text.startsWith("−")) || (multiplyOrDivide && fraction) ? "(" + text + ")" : text;
        }
    }

    private enum Grouping { EXPLICIT, CHECKED, NAMED_OPERAND }

    private String parse(boolean allowComparison, Grouping grouping) {
        Operand first = operand();
        if (first == null) return null;
        boolean adjacentProduct = first.implicitProduct && !first.fractionalCoefficient;
        StringBuilder result = new StringBuilder(first.text);
        char comparison = 0;
        boolean equalityChain = false;
        int groupStart = 0;
        char groupOperator = 0;
        boolean ambiguousGroup = false;
        int operandStart = 0;
        int proposedGroupStart = -1;
        int trailingOperators = 0;
        char proposedGroupOuterOperator = 0;
        boolean additiveFactorNeedsResult = false;
        int proposedGroups = 0;
        while (true) {
            Matcher operator = take(OPERATOR);
            boolean linked = operator == null && take(GROUP_LINK) != null;
            if (operator == null && !linked) break;
            // A conjunction connects only the two operands of one named calculation.
            if (linked && groupOperator != 0 && !(grouping == Grouping.NAMED_OPERAND
                    && (groupOperator == '×' || groupOperator == '÷'))) return null;
            Operand next = operand();
            if (next == null) return null;
            Matcher suffix = take(GROUP_SUFFIX);
            char namedOperator = suffix == null ? 0
                : GROUP_OPERATORS.charAt(GROUP_SUFFIXES.indexOf(suffix.group(1).charAt(0)));
            if (linked && namedOperator == 0) return null;
            char symbol = linked ? namedOperator : operatorSymbol(operator);
            if ("+−×÷".indexOf(symbol) < 0) {
                if (!allowComparison || (comparison != 0 && (comparison != '=' || symbol != '='))) return null;
                equalityChain = comparison == '=';
                comparison = symbol;
                groupStart = result.length() + 1;
                groupOperator = 0;
                ambiguousGroup = false;
                proposedGroupStart = -1;
            } else {
                if (grouping == Grouping.NAMED_OPERAND) {
                    // A named product, sum or quotient can start after a different multiplication or division.
                    if (linked || symbol != groupOperator) {
                        proposedGroupStart = groupOperator == '×' || groupOperator == '÷' ? operandStart : -1;
                        proposedGroupOuterOperator = groupOperator;
                        trailingOperators = 0;
                    }
                    trailingOperators++;
                } else if (grouping == Grouping.CHECKED) {
                    if ((symbol == '+' || symbol == '−') && (groupOperator == '×' || groupOperator == '÷')) {
                        proposedGroupStart = operandStart;
                    } else if (symbol != '+' || groupOperator != '+') {
                        proposedGroupStart = -1;
                    }
                }
                ambiguousGroup |= groupOperator != 0
                    && (linked || groupOperator != symbol || symbol == '−' || symbol == '÷');
                groupOperator = symbol;
            }
            // A reviewed fractional coefficient has explicit coefficient parentheses.
            // Dividing by the whole product still needs parentheses around both factors.
            if ((symbol == '÷' || symbol == '×' && grouping != Grouping.NAMED_OPERAND)
                    && (adjacentProduct || next.implicitProduct && (!next.fractionalCoefficient || symbol == '÷'))) {
                return null;
            }
            adjacentProduct = next.implicitProduct && !next.fractionalCoefficient;
            if (symbol == '=' && result.charAt(result.length() - 1) == '!') {
                // Keep factorial followed by equality distinct from the ASCII spelling of inequality.
                result.append(" = ");
            } else {
                result.append(symbol);
            }
            operandStart = result.length();
            result.append(next.after(symbol));
            hasMath = true;
            if (suffix != null) {
                // A named group can wrap a homogeneous calculation on this side of the comparison.
                if (groupOperator != namedOperator) return null;
                int start = groupStart;
                if (ambiguousGroup) {
                    if (proposedGroupStart < 0 || grouping == Grouping.CHECKED && proposedGroups != 0) return null;
                    // Repeated divisions or subtractions need an explicit boundary to name their result.
                    if (grouping == Grouping.NAMED_OPERAND && trailingOperators > 1
                            && (namedOperator == '−' || namedOperator == '÷')) return null;
                    if (proposedGroupOuterOperator == '×' && (namedOperator == '+' || namedOperator == '−')) {
                        additiveFactorNeedsResult = true;
                    }
                    start = proposedGroupStart;
                    proposedGroups++;
                }
                result.insert(start, '(').append(')');
                Matcher power = take(POWER);
                if (power != null) {
                    String exponent = exponent(power);
                    if (exponent == null) return null;
                    result.append(exponent);
                }
                groupOperator = 0;
                operandStart = start;
                proposedGroupStart = -1;
                adjacentProduct = false;
            }
        }
        if (grouping != Grouping.EXPLICIT && proposedGroups == 0) return null;
        // Agreement alone cannot justify two independently inferred numeric boundaries.
        if (grouping == Grouping.NAMED_OPERAND && proposedGroups > 1 && !hasVariable) return null;
        if (additiveFactorNeedsResult && comparison != '=') return null;
        if (equalityChain && hasVariable) return null;
        // A phrase like “二的平方根” can be ordinary prose. Require an explicit comparison.
        if (allowComparison && comparison == 0 && hasPostfixRadical) return null;
        String rendered = result.toString();
        if (comparison != 0 && hasUnits) {
            // A bare numerical side leaves the scope of a comparison with units unclear.
            for (String side : rendered.split("[=≠≥≤><≈]")) {
                if (!VARIABLE.matcher(side).find()) return null;
            }
        }
        return rendered;
    }

    private static char operatorSymbol(Matcher operator) {
        int group = 1;
        while (operator.group(group) == null) group++;
        return OPERATORS.charAt(group - 1);
    }

    private static String functionName(Matcher function) {
        int group = 1;
        while (function.group(group) == null) group++;
        return FUNCTION_NAMES[group - 1];
    }

    private Operand operand() {
        return operand(true);
    }

    private Operand operand(boolean readSimpleFraction) {
        boolean negative = take(NEGATIVE) != null;
        Matcher radicalPrefix = take(RADICAL);
        Matcher function = take(FUNCTION);
        boolean grouped = take(OPEN) != null || function == null && inferBrackets && take(BARE_BRACKET) != null;
        if (function != null && !grouped) return null;
        String base;
        boolean fraction = false;
        boolean mixedFraction = false;
        boolean percent = false;
        boolean quantity = false;
        boolean implicitProduct = false;
        boolean fractionalCoefficient = false;
        if (grouped) {
            if (function != null) take(FORMULA_PAUSE);
            String inside = parse(false, Grouping.EXPLICIT);
            if (inside == null) return null;
            if (function != null) take(FORMULA_PAUSE);
            if (take(CLOSE) == null
                    && (function != null || !inferBrackets || take(BARE_BRACKET) == null)) return null;
            String name = function == null ? "" : functionName(function);
            // Use an explicit function for a nested absolute value so adjacent bars do not look like a norm.
            base = name.equals("abs") && inside.indexOf('|') < 0 ? "|" + inside + "|" : name + "(" + inside + ")";
            hasFunction |= function != null;
        } else {
            Matcher mixed = take(readSimpleFraction ? MIXED_FRACTION : PAUSED_MIXED_FRACTION);
            Matcher percentage = mixed == null ? take(PERCENTAGE) : null;
            Matcher chinese = readSimpleFraction && mixed == null && percentage == null
                ? take(reviewAlgebraFractions ? ALGEBRA_FRACTION : CHINESE_FRACTION) : null;
            Matcher english = mixed == null && percentage == null && chinese == null ? take(ENGLISH_FRACTION) : null;
            Matcher coefficient = mixed == null && percentage == null && chinese == null && english == null
                && radicalPrefix == null ? take(COEFFICIENT_TERM) : null;
            if (mixed != null) {
                BigInteger whole = new BigInteger(number(mixed.group(1)));
                BigInteger denominator = new BigInteger(number(mixed.group(2)));
                BigInteger numerator = new BigInteger(number(mixed.group(3)));
                if (whole.signum() <= 0 || numerator.signum() <= 0 || numerator.compareTo(denominator) >= 0) return null;
                base = "(" + whole + "+" + numerator + "/" + denominator + ")";
                mixedFraction = true;
                quantity = true;
            } else if (percentage != null) {
                base = number(percentage.group(1) == null ? percentage.group(2) : percentage.group(1)) + "%";
                percent = true;
            } else if (chinese != null) {
                String denominator = reviewAlgebraFractions ? fractionComponent(chinese.group(1)) : number(chinese.group(1));
                String numerator = reviewAlgebraFractions ? fractionComponent(chinese.group(2)) : number(chinese.group(2));
                if (denominator.matches("0+")) return null;
                base = numerator + "/" + denominator;
                boolean symbolic = reviewAlgebraFractions
                    && (Character.isLetter(numerator.charAt(0)) || Character.isLetter(denominator.charAt(0)));
                Matcher variable = reviewAlgebraFractions && !symbolic && radicalPrefix == null
                    ? take(FRACTION_COEFFICIENT) : null;
                hasAlgebraFraction |= symbolic || variable != null;
                hasVariable |= symbolic || variable != null;
                fraction = true;
                quantity = !symbolic;
                if (variable != null) {
                    base = "(" + base + ")" + coefficientLetter(variable);
                    fraction = false;
                    quantity = false;
                    implicitProduct = true;
                    fractionalCoefficient = true;
                }
            } else if (english != null) {
                base = englishFraction(english);
                if (base == null) return null;
                fraction = true;
                quantity = true;
            } else if (coefficient != null) {
                base = number(coefficient.group("value")) + coefficientLetter(coefficient);
                implicitProduct = true;
                hasVariable = true;
            } else {
                Matcher greek = take(SPOKEN_GREEK);
                if (greek != null) {
                    char letter = GREEK_NAMES.get(greek.group(3).toLowerCase(Locale.ROOT));
                    String englishCase = greek.group(1);
                    String chineseCase = greek.group(2);
                    boolean uppercase = "capital".equalsIgnoreCase(englishCase)
                        || "uppercase".equalsIgnoreCase(englishCase)
                        || (chineseCase != null && chineseCase.charAt(0) == '大');
                    // Preserve the existing meaning of unqualified pi in short expressions.
                    spokenGreek |= letter != 'π' || englishCase != null || chineseCase != null;
                    base = String.valueOf(uppercase ? Character.toUpperCase(letter) : letter);
                    hasVariable = true;
                } else {
                    Matcher atom = take(ATOM);
                    if (atom == null) return null;
                    quantity = atom.group(1) != null;
                    hasVariable |= !quantity;
                    if (quantity) {
                        base = number(atom.group(1));
                    } else {
                        base = atom.group(3) != null ? latinCase(atom.group(3), atom.group(2)) : atom.group();
                    }
                }
            }
        }
        Matcher subscript = take(SUBSCRIPT);
        boolean explicitSubscript = subscript != null;
        if (!explicitSubscript && VARIABLE.matcher(base).matches()) subscript = take(SHORT_SUBSCRIPT);
        Matcher writtenSubscript = subscript == null ? take(WRITTEN_SUBSCRIPT) : null;
        if (subscript != null) {
            String index = renderIndex(subscript.group(1));
            if (index == null || percent || !explicitSubscript && index.length() > 2) return null;
            base = (fraction ? "(" + base + ")" : base) + index;
            fraction = false;
        } else if (writtenSubscript != null) {
            if (percent) return null;
            base = (fraction ? "(" + base + ")" : base) + writtenSubscript.group();
            fraction = false;
        }
        boolean mayHaveUnit = quantity && radicalPrefix == null && subscript == null && writtenSubscript == null;
        // Read a unit such as “平方厘米” before interpreting “平方” as the value's power.
        String unit = mayHaveUnit ? unitExpression() : null;
        Matcher radicalSuffix = unit == null ? take(POSTFIX_RADICAL) : null;
        if (radicalSuffix != null) {
            // Explicit parentheses can make the scope of a signed or fractional operand clear.
            if (radicalPrefix != null || negative || fraction || mixedFraction || percent || implicitProduct) return null;
            hasPostfixRadical = true;
        }
        boolean radical = radicalPrefix != null || radicalSuffix != null;
        Matcher power = unit == null ? take(POWER) : null;
        if (power != null) {
            // A sign or radical combined with a power needs explicit grouping from the speaker.
            if (negative || radical) return null;
            String exponent = exponent(power);
            if (exponent == null) return null;
            base = (fraction || percent ? "(" + base + ")" : base) + exponent;
            if (subscript == null && writtenSubscript == null) {
                Matcher followingIndex = take(SUBSCRIPT);
                if (followingIndex != null) {
                    String index = renderIndex(followingIndex.group(1));
                    if (index == null || percent) return null;
                    base += index;
                    mayHaveUnit = false;
                }
            }
        }
        boolean factorial = unit == null && take(FACTORIAL) != null;
        if (factorial) {
            // Other operand shapes need a spoken pair of parentheses to make the scope clear.
            if (negative || radical || power != null || function != null
                    || !grouped && !FACTORIAL_OPERAND.matcher(base).matches())
                return null;
            base += "!";
        }
        if (unit == null && power != null && mayHaveUnit) unit = unitExpression();
        if (unit != null && power != null
            && (power.group().endsWith("平方") || power.group().endsWith("立方"))) return null;
        // “A sub 2” and fractional measurements also occur outside formulas.
        hasMath |= grouped || (fraction || mixedFraction) && unit == null
            || radical || explicitSubscript || writtenSubscript != null
            || power != null || factorial;
        if (unit != null) {
            hasUnits = true;
            base = (fraction && power == null ? "(" + base + ")" : base) + " " + unit;
            fraction = false;
        }
        if (radical) {
            boolean cube = radicalSuffix != null ? radicalSuffix.group(1).equals("立")
                : radicalPrefix.group().equals("∛") || "cube".equalsIgnoreCase(radicalPrefix.group(1));
            base = (cube ? "∛" : "√") + ((grouped && function == null) || base.length() == 1
                ? base : "(" + base + ")");
        }
        return new Operand(negative ? "−" + base : base, fraction && !radical && power == null,
            implicitProduct, fractionalCoefficient);
    }

    private String unitExpression() {
        int start = at;
        String first = unitFactor();
        if (first == null) {
            at = start;
            return null;
        }
        int end = at;
        if (take(UNIT_TIMES) != null) {
            String factor = unitFactor();
            if (factor != null) {
                first += "·" + factor;
                end = at;
            }
        }
        at = end;
        if (take(UNIT_PER) != null) {
            String denominator = unitFactor();
            if (denominator != null) return first + "/" + denominator;
        }
        at = end;
        return first;
    }

    private String unitFactor() {
        Matcher prefix = take(UNIT_PREFIX);
        Matcher name = take(UNIT);
        if (name == null) return null;
        String text = name.group(1);
        String symbol = UNIT_NAMES.getOrDefault(text.toLowerCase(Locale.ROOT), text).replace('µ', 'μ');
        Matcher suffix = prefix == null ? take(UNIT_SUFFIX) : null;
        Matcher scale = prefix == null ? suffix : prefix;
        if (scale == null) return symbol;
        String word = scale.group().trim().toLowerCase(Locale.ROOT);
        return symbol + (word.equals("平方") || word.startsWith("square") || word.equals("²") ? "²" : "³");
    }

    private static Map<String, String> unitNames() {
        Map<String, String> names = new LinkedHashMap<>();
        addUnit(names, "km", "千米 公里 kilometer kilometers kilometre kilometres");
        addUnit(names, "cm", "厘米 公分 centimeter centimeters centimetre centimetres");
        addUnit(names, "mm", "毫米 millimeter millimeters millimetre millimetres");
        addUnit(names, "dm", "分米 decimeter decimeters decimetre decimetres");
        addUnit(names, "μm", "微米 micrometer micrometers micrometre micrometres");
        addUnit(names, "nm", "纳米 奈米 nanometer nanometers nanometre nanometres");
        addUnit(names, "m", "公尺 米 meter meters metre metres");
        addUnit(names, "kg", "千克 公斤 kilogram kilograms");
        addUnit(names, "mg", "毫克 milligram milligrams");
        addUnit(names, "g", "公克 克 gram grams");
        addUnit(names, "ms", "毫秒 millisecond milliseconds");
        addUnit(names, "μs", "微秒 microsecond microseconds");
        addUnit(names, "ns", "纳秒 nanosecond nanoseconds");
        addUnit(names, "s", "秒钟 秒 second seconds");
        addUnit(names, "min", "分钟 minute minutes");
        addUnit(names, "h", "小时 小時 hour hours");
        addUnit(names, "mL", "毫升 milliliter milliliters millilitre millilitres");
        addUnit(names, "L", "公升 升 liter liters litre litres");
        addUnit(names, "N", "牛顿 牛頓 牛 newton newtons");
        addUnit(names, "kJ", "千焦耳 千焦 kilojoule kilojoules");
        addUnit(names, "J", "焦耳 焦 joule joules");
        addUnit(names, "kW", "千瓦 kilowatt kilowatts");
        addUnit(names, "W", "瓦特 瓦 watt watts");
        addUnit(names, "kV", "千伏 kilovolt kilovolts");
        addUnit(names, "mV", "毫伏 millivolt millivolts");
        addUnit(names, "V", "伏特 伏 volt volts");
        addUnit(names, "mA", "毫安 milliamp milliampere milliamps milliamperes");
        addUnit(names, "A", "安培 amp ampere amps amperes");
        addUnit(names, "Ω", "欧姆 歐姆 ohm ohms");
        addUnit(names, "MPa", "兆帕 megapascal megapascals");
        addUnit(names, "kPa", "千帕 kilopascal kilopascals");
        addUnit(names, "Pa", "帕斯卡 帕 pascal pascals");
        addUnit(names, "MHz", "兆赫兹 兆赫 megahertz");
        addUnit(names, "kHz", "千赫兹 千赫 kilohertz");
        addUnit(names, "Hz", "赫兹 赫茲 赫 hertz");
        addUnit(names, "K", "开尔文 開爾文 kelvin kelvins");
        addUnit(names, "°C", "摄氏度 攝氏度 degree_celsius degrees_celsius");
        return names;
    }

    private static void addUnit(Map<String, String> names, String symbol, String aliases) {
        for (String name : aliases.split(" ")) names.put(name.replace("_", " "), symbol);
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
        String value = power.group(1);
        if (value == null) value = power.group(2);
        if (value == null) value = power.group(3);
        if (value == null) value = power.group("upperIndex");
        if (value == null) return spoken;
        value = value.trim();
        Matcher sign = SCRIPT_NEGATIVE.matcher(value);
        boolean negative = sign.lookingAt();
        String magnitude = negative ? value.substring(sign.end()).trim() : value;
        int letter = scriptLetterIndex(magnitude, POWER_LETTERS);
        if (letter >= 0) return (negative ? "⁻" : "") + POWER_GLYPHS.charAt(letter);
        String integer = power.group(3) == null ? number(magnitude) : englishOrdinal(magnitude.toLowerCase(Locale.ROOT));
        String script = scriptDigits(integer, SUPERSCRIPTS);
        return script == null ? null : negative ? "⁻" + script : script;
    }

    private static String englishOrdinal(String value) {
        Matcher written = NUMERIC_ORDINAL.matcher(value);
        if (written.matches()) {
            String digits = written.group(1);
            int ordinal = Integer.parseInt(digits);
            int ones = ordinal % 10;
            int lastTwo = ordinal % 100;
            String suffix = ones < ORDINAL_SUFFIXES.size() && (lastTwo < 11 || lastTwo > 13)
                ? ORDINAL_SUFFIXES.get(ones) : "th";
            return written.group(2).equals(suffix) ? digits : "";
        }
        int single = ENGLISH_ORDINALS.indexOf(value);
        if (single >= 0) return Integer.toString(single);
        int tens = ENGLISH_ORDINAL_TENS.indexOf(value);
        if (tens >= 0) return Integer.toString((tens + 2) * 10);
        String[] parts = value.split(ENGLISH_TENS_SEPARATOR);
        return Integer.toString((ENGLISH_TENS.indexOf(parts[0]) + 2) * 10 + ENGLISH_ORDINALS.indexOf(parts[1]));
    }

    private static String renderIndex(String value) {
        int letter = scriptLetterIndex(value, INDEX_LETTERS);
        if (letter >= 0) return String.valueOf(INDEX_GLYPHS.charAt(letter));
        Matcher sign = SCRIPT_NEGATIVE.matcher(value);
        boolean negative = sign.lookingAt();
        String magnitude = negative ? value.substring(sign.end()) : value;
        String digits = scriptDigits(number(magnitude), SUBSCRIPTS);
        return negative && digits != null ? "₋" + digits : digits;
    }

    private static String lowerScriptLetter(String letters) {
        return "(?:(?-i:[" + letters + "])|" + LOWERCASE_CUE + "[" + letters + "])";
    }

    private static int scriptLetterIndex(String value, String letters) {
        if (value.length() == 1) return letters.indexOf(value.charAt(0));
        Matcher label = LOWERCASE_LABEL.matcher(value);
        return label.lookingAt() && label.end() + 1 == value.length()
            ? letters.indexOf(Character.toLowerCase(value.charAt(label.end()))) : -1;
    }

    private static String scriptDigits(String integer, String alphabet) {
        if (!integer.matches("[0-9]{1,4}")) return null;
        StringBuilder result = new StringBuilder(integer.length());
        for (int index = 0; index < integer.length(); index++) {
            result.append(alphabet.charAt(integer.charAt(index) - '0'));
        }
        return result.toString();
    }

    private static String number(String value) {
        // The grammar only allows whitespace inside a number with English place-value words.
        if ((!value.isEmpty() && value.charAt(0) < 128 && Character.isLetter(value.charAt(0)))
                || value.indexOf(' ') >= 0 || value.indexOf('\t') >= 0) {
            return englishNumber(value.toLowerCase(Locale.ROOT));
        }
        int majorUnit = value.indexOf('亿');
        int places = 8;
        if (majorUnit < 0) {
            majorUnit = value.indexOf('万');
            places = 4;
        }
        if (majorUnit >= 0) {
            BigDecimal major = new BigDecimal(number(value.substring(0, majorUnit))).scaleByPowerOfTen(places);
            String remainder = value.substring(majorUnit + 1);
            BigDecimal minor = remainder.isEmpty() ? BigDecimal.ZERO : new BigDecimal(number(remainder));
            return major.add(minor).toPlainString();
        }
        StringBuilder result = new StringBuilder(value.length());
        int point = 0;
        while (point < value.length() && "点.．".indexOf(value.charAt(point)) < 0) point++;
        int sum = 0;
        for (int index = 0; index < point; index++) {
            char current = value.charAt(index);
            int place = PLACE_UNITS.indexOf(current);
            if (place < 0) {
                result.append(digit(current));
            } else {
                int coefficient = result.length() == 0 ? 1 : result.charAt(result.length() - 1) - '0';
                if (place == 0 && coefficient == 0) coefficient = 1;
                sum += coefficient * PLACE_VALUES[place];
                result.setLength(0);
            }
        }
        if (sum != 0) {
            if (result.length() != 0) sum += result.charAt(result.length() - 1) - '0';
            result.setLength(0);
            result.append(sum);
        }
        if (point < value.length()) {
            result.append('.');
            for (int index = point + 1; index < value.length(); index++) result.append(digit(value.charAt(index)));
        }
        return result.toString();
    }

    private static String englishNumber(String value) {
        int ordinal = ENGLISH_ORDINALS.indexOf(value);
        if (ordinal >= 0) return Integer.toString(ordinal);
        String[] parts = value.split(ENGLISH_DECIMAL_POINT, 2);
        StringBuilder result = new StringBuilder().append(englishInteger(parts[0]));
        if (parts.length == 2) {
            result.append('.');
            for (String digit : parts[1].split(ENGLISH_SPACE)) {
                result.append(digit.equals("oh") ? 0 : ENGLISH_NUMBERS.indexOf(digit));
            }
        }
        return result.toString();
    }

    private static String englishScale(String name, String remainder) {
        return "(?:a|" + ENGLISH_PLACE_GROUP + ")" + ENGLISH_SPACE + name
            + "(?:" + ENGLISH_REMAINDER + "(?:" + remainder + "))?";
    }

    // The operand patterns validate the order of place-value words before reaching this method.
    private static long englishInteger(String value) {
        long total = 0;
        int group = 0;
        for (String word : value.split(ENGLISH_TENS_SEPARATOR)) {
            switch (word) {
                case "and":
                    break;
                case "a":
                    group += 1;
                    break;
                case "hundred":
                    group *= 100;
                    break;
                case "thousand":
                    total += group * 1000L;
                    group = 0;
                    break;
                case "million":
                    total += group * 1_000_000L;
                    group = 0;
                    break;
                case "billion":
                    total += group * 1_000_000_000L;
                    group = 0;
                    break;
                default:
                    if (Character.isDigit(word.charAt(0))) {
                        group += Integer.parseInt(word);
                        break;
                    }
                    int cardinal = ENGLISH_NUMBERS.indexOf(word);
                    group += cardinal >= 0 ? cardinal : (ENGLISH_TENS.indexOf(word) + 2) * 10;
            }
        }
        return total + group;
    }

    private static char digit(char value) {
        if (value == '两') return '2';
        if (value == '〇') return '0';
        int digit = DIGITS.indexOf(value);
        return digit >= 0 ? (char) ('0' + digit) : value;
    }
}
