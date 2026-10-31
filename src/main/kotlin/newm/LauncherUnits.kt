package newm

/**
 * Unit conversion for the launcher: "10 km to mi", "72 f in c", "5 гб в мб", "1.5h to min",
 * "255 to hex". Only arithmetic on a table of units; no network, so no currencies. A unit alone
 * ("10 km") goes to its usual counterpart. Pure: tested without a screen.
 */
internal object UnitConverter {

    /** A unit: its [name] as shown, its [dimension], how many of the dimension's base one is. Temperatures and bases are worked out apart. */
    class Unit(val name: String, val dimension: String, val factor: Double, val usualTo: String? = null)

    /** What was asked: [amount] of [from] in [to], and what it comes to. */
    data class Conversion(val amount: Double, val from: String, val to: String, val value: Double, val text: String, val dimension: String)

    private val units = LinkedHashMap<String, Unit>()
    private val byName = LinkedHashMap<String, Unit>()

    private fun unit(name: String, dimension: String, factor: Double, usualTo: String?, vararg aliases: String) {
        val u = Unit(name, dimension, factor, usualTo)
        byName[name] = u
        units[name] = u
        // (Small letters reach the first unit so named: "mb" is the megabyte, only "Mb" the megabit.)
        units.putIfAbsent(name.lowercase(), u)
        for (a in aliases) units[a] = u
    }

    init {
        // Length (metres).
        unit("mm", "length", 0.001, "in", "millimetre", "millimeter", "millimetres", "millimeters", "мм", "миллиметр", "миллиметра", "миллиметров", "миллиметрах")
        unit("cm", "length", 0.01, "in", "centimetre", "centimeter", "centimetres", "centimeters", "см", "сантиметр", "сантиметра", "сантиметров", "сантиметрах")
        unit("m", "length", 1.0, "ft", "metre", "meter", "metres", "meters", "м", "метр", "метра", "метров", "метрах", "метры")
        unit("km", "length", 1000.0, "mi", "kilometre", "kilometer", "kilometres", "kilometers", "км", "километр", "километра", "километров", "километрах", "километры")
        unit("in", "length", 0.0254, "cm", "inch", "inches", "\"", "дюйм", "дюйма", "дюймов", "дюймах", "дюймы")
        unit("ft", "length", 0.3048, "m", "foot", "feet", "'", "фут", "фута", "футов", "футах", "футы")
        unit("yd", "length", 0.9144, "m", "yard", "yards", "ярд", "ярда", "ярдов", "ярдах", "ярды")
        unit("mi", "length", 1609.344, "km", "mile", "miles", "миля", "мили", "миль", "милях", "милю")
        unit("nmi", "length", 1852.0, "km", "морская миля")
        // Mass (grams).
        unit("mg", "mass", 0.001, "g", "milligram", "milligrams", "мг", "миллиграмм", "миллиграммов", "миллиграммах")
        unit("g", "mass", 1.0, "oz", "gram", "grams", "г", "гр", "грамм", "грамма", "граммов", "граммах")
        unit("kg", "mass", 1000.0, "lb", "kilogram", "kilograms", "кг", "килограмм", "килограмма", "килограммов", "килограммах")
        unit("t", "mass", 1_000_000.0, "lb", "tonne", "tonnes", "ton", "тонна", "тонны", "тонн", "тоннах")
        unit("oz", "mass", 28.349523125, "g", "ounce", "ounces", "унция", "унции", "унций", "унциях")
        unit("lb", "mass", 453.59237, "kg", "lbs", "pound", "pounds", "фунт", "фунта", "фунтов", "фунтах")
        // Volume (litres).
        unit("ml", "volume", 0.001, "floz", "millilitre", "milliliter", "millilitres", "milliliters", "мл", "миллилитр", "миллилитров", "миллилитрах")
        unit("l", "volume", 1.0, "gal", "litre", "liter", "litres", "liters", "л", "литр", "литра", "литров", "литрах")
        unit("gal", "volume", 3.785411784, "l", "gallon", "gallons", "галлон", "галлона", "галлонов", "галлонах")
        unit("floz", "volume", 0.0295735295625, "ml", "fl oz")
        unit("cup", "volume", 0.2365882365, "ml", "cups")
        // Area (square metres).
        unit("m²", "area", 1.0, "ft²", "m2", "sqm", "м2", "м²")
        unit("km²", "area", 1_000_000.0, "mi²", "km2", "км2", "км²")
        unit("ft²", "area", 0.09290304, "m²", "ft2", "sqft")
        unit("mi²", "area", 2589988.110336, "km²", "mi2")
        unit("ha", "area", 10_000.0, "acre", "hectare", "hectares", "га", "гектар", "гектара", "гектаров", "гектарах")
        unit("acre", "area", 4046.8564224, "ha", "acres", "акр", "акра", "акров", "акрах")
        // Speed (metres a second).
        unit("m/s", "speed", 1.0, "km/h", "м/с", "mps")
        unit("km/h", "speed", 1 / 3.6, "mph", "kmh", "kph", "км/ч")
        unit("mph", "speed", 0.44704, "km/h", "миль/ч")
        unit("kn", "speed", 1852.0 / 3600, "km/h", "knot", "knots", "узел", "узла", "узлов", "узлах")
        // Time (seconds).
        unit("ms", "time", 0.001, "s", "millisecond", "milliseconds", "мс", "миллисекунда", "миллисекунд", "миллисекундах")
        unit("s", "time", 1.0, "min", "sec", "secs", "second", "seconds", "с", "сек", "секунда", "секунды", "секунд", "секундах")
        unit("min", "time", 60.0, "s", "mins", "minute", "minutes", "мин", "минута", "минуты", "минут", "минутах")
        unit("h", "time", 3600.0, "min", "hr", "hrs", "hour", "hours", "ч", "час", "часа", "часов", "часах")
        unit("d", "time", 86400.0, "h", "day", "days", "д", "дн", "день", "дня", "дней", "днях", "сут", "сутки", "суток")
        unit("week", "time", 604800.0, "d", "weeks", "нед", "неделя", "недели", "недель", "неделях")
        unit("year", "time", 31557600.0, "d", "years", "yr", "год", "года", "лет", "годах")
        // Data (bytes; "MB" a thousand, "MiB" a thousand and twenty-four; "Mb" megabits).
        unit("B", "data", 1.0, "KB", "byte", "bytes", "б", "байт", "байта", "байтов", "байтах")
        unit("KB", "data", 1e3, "KiB", "kilobyte", "kilobytes", "кб", "килобайт", "килобайта", "килобайтов", "килобайтах")
        unit("MB", "data", 1e6, "MiB", "megabyte", "megabytes", "мб", "мегабайт", "мегабайта", "мегабайтов", "мегабайтах")
        unit("GB", "data", 1e9, "GiB", "gigabyte", "gigabytes", "гб", "гигабайт", "гигабайта", "гигабайтов", "гигабайтах")
        unit("TB", "data", 1e12, "TiB", "terabyte", "terabytes", "тб", "терабайт", "терабайта", "терабайтов", "терабайтах")
        unit("KiB", "data", 1024.0, "KB", "кибибайт")
        unit("MiB", "data", 1048576.0, "MB", "мебибайт")
        unit("GiB", "data", 1073741824.0, "GB", "гибибайт")
        unit("TiB", "data", 1099511627776.0, "TB", "тебибайт")
        unit("bit", "data", 0.125, "B", "bits", "бит", "бита", "битов", "битах")
        unit("Kb", "data", 125.0, "KB", "kbit", "кбит")
        unit("Mb", "data", 125_000.0, "MB", "mbit", "мбит")
        unit("Gb", "data", 125_000_000.0, "GB", "gbit", "гбит")
        // Pressure (pascals).
        unit("Pa", "pressure", 1.0, "kPa", "па")
        unit("kPa", "pressure", 1000.0, "psi", "кпа")
        unit("bar", "pressure", 100_000.0, "psi", "бар", "бара", "баров")
        unit("atm", "pressure", 101325.0, "kPa", "атм")
        unit("psi", "pressure", 6894.757293168, "bar")
        unit("mmHg", "pressure", 133.322387415, "kPa", "мм рт ст", "ммртст")
        // Energy (joules).
        unit("J", "energy", 1.0, "cal", "joule", "joules", "дж", "джоуль", "джоулей")
        unit("kJ", "energy", 1000.0, "kcal", "кдж")
        unit("cal", "energy", 4.184, "J", "калория", "калории", "калорий")
        unit("kcal", "energy", 4184.0, "kJ", "ккал")
        unit("Wh", "energy", 3600.0, "J", "втч", "вт*ч")
        unit("kWh", "energy", 3_600_000.0, "kJ", "квтч", "квт*ч")
        // Angles (degrees; "deg" not a temperature).
        unit("deg", "angle", 1.0, "rad", "degree", "degrees", "градус", "градуса", "градусов", "градусах")
        unit("rad", "angle", 180 / Math.PI, "deg", "radian", "radians", "радиан", "радиана", "радианов", "радианах")
        // Temperatures: factor unused.
        unit("°C", "temperature", 0.0, "°F", "c", "celsius", "цельсий", "цельсия", "цельсиях", "°c", "ц")
        unit("°F", "temperature", 0.0, "°C", "f", "fahrenheit", "фаренгейт", "фаренгейта", "фаренгейтах", "°f", "ф")
        unit("K", "temperature", 0.0, "°C", "kelvin", "кельвин", "кельвина", "кельвинах", "к")
    }

    private fun find(word: String): Unit? = units[word.trim()] ?: units[word.trim().lowercase()]

    private fun toCelsius(v: Double, u: String) = when (u) { "°F" -> (v - 32) * 5 / 9; "K" -> v - 273.15; else -> v }
    private fun fromCelsius(v: Double, u: String) = when (u) { "°F" -> v * 9 / 5 + 32; "K" -> v + 273.15; else -> v }

    /** [amount] of [from] in [to] (of one dimension). */
    fun convert(amount: Double, from: Unit, to: Unit): Double =
        if (from.dimension == "temperature") fromCelsius(toCelsius(amount, from.name), to.name) else amount * from.factor / to.factor

    private val BETWEEN = Regex("""\s+(?:to|in|into|as|в|во|на)\s+|\s*(?:->|→|=)\s*""", RegexOption.IGNORE_CASE)
    private val AMOUNT = Regex("""^=?\s*([-+]?\d[\d\s]*(?:[.,]\d+)?)\s*(.*)$""")
    private val BASES = mapOf("hex" to 16, "dec" to 10, "oct" to 8, "bin" to 2, "шестн" to 16, "дес" to 10, "восьм" to 8, "двоич" to 2)
    private val BASE_NUMBER = Regex("""^=?\s*(0x[0-9a-f]+|0b[01]+|0o[0-7]+|\d+)\s*$""", RegexOption.IGNORE_CASE)

    /** What [text] asks, or null when it is no conversion. */
    fun read(text: String): Conversion? {
        val t = text.trim()
        if (t.length < 3 || t.length > 64 || !(t[0].isDigit() || t[0] in "-+=")) return null
        val parts = BETWEEN.split(t.removePrefix("=").trim(), 2)
        readBase(parts)?.let { return it }
        val m = AMOUNT.find(parts[0].trim()) ?: return null
        val amount = m.groupValues[1].replace(" ", "").replace(',', '.').toDoubleOrNull() ?: return null
        val from = find(m.groupValues[2]) ?: return null
        val to = if (parts.size > 1) find(parts[1]) ?: return null else from.usualTo?.let { byName[it] } ?: return null
        if (to.dimension != from.dimension) return null
        val value = convert(amount, from, to)
        return Conversion(amount, from.name, to.name, value, Calculator.format(value), from.dimension)
    }

    // "255 to hex", "0xff to dec", "0b101" alone: to decimal.
    private fun readBase(parts: List<String>): Conversion? {
        val m = BASE_NUMBER.find(parts[0].trim()) ?: return null
        val word = m.groupValues[1].lowercase()
        val number = when {
            word.startsWith("0x") -> word.drop(2).toLongOrNull(16)
            word.startsWith("0b") -> word.drop(2).toLongOrNull(2)
            word.startsWith("0o") -> word.drop(2).toLongOrNull(8)
            else -> word.toLongOrNull()
        } ?: return null
        val prefixed = word.startsWith("0") && word.length > 2 && !word[1].isDigit()
        val base = if (parts.size > 1) BASES[parts[1].trim().lowercase()] ?: return null else if (prefixed) 10 else return null
        return Conversion(number.toDouble(), word, "base $base", number.toDouble(), baseText(number, base), "base")
    }

    /** [number] in [base], with its usual start ("0xff"). */
    fun baseText(number: Long, base: Int): String = when (base) {
        16 -> "0x" + number.toString(16)
        8 -> "0o" + number.toString(8)
        2 -> "0b" + number.toString(2)
        else -> number.toString()
    }

    /** [c] in the other units of its dimension, for its panel ("6.214 mi", "6214 m"). */
    fun others(c: Conversion): List<String> {
        if (c.dimension == "base") return listOf(16, 10, 8, 2).map { baseText(c.value.toLong(), it) }
        val from = byName[c.from] ?: return emptyList()
        return byName.values.filter { it.dimension == c.dimension && it !== from }.map { Calculator.format(convert(c.amount, from, it)) + " " + it.name }
    }
}
