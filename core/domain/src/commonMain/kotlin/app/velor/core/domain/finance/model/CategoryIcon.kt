package app.velor.core.domain.finance.model

enum class CategoryIcon(val key: String) {
    BILL("bill"),
    HOME("home"),
    CAR("car"),
    GROCERIES("groceries"),
    SUBSCRIPTION("subscription"),
    FOOD("food"),
    COFFEE("coffee"),
    HEALTH("health"),
    FITNESS("fitness"),
    EDUCATION("education"),
    CLOTHING("clothing"),
    GIFT("gift"),
    PET("pet"),
    TRAVEL("travel"),
    LEISURE("leisure"),
    INTERNET("internet"),
    ENERGY("energy"),
    REPAIR("repair"),
    SALARY("salary"),
    WORK("work"),
    REFUND("refund"),
    YIELD("yield"),
    OTHER("other"),
    TAG("tag"),
    ;

    companion object {
        fun fromKey(key: String?): CategoryIcon? = entries.firstOrNull { it.key == key }
    }
}
