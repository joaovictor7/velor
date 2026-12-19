package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.DefaultCategory
import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryIconsTest {

    private fun assertSuggests(icon: CategoryIcon, vararg names: String) = names.forEach {
        assertEquals(icon, suggestedCategoryIcon(it), "name \"$it\"")
    }

    @Test
    fun portugueseNamesOfTheDefaultCategories() {
        assertSuggests(CategoryIcon.BILL, "Pagamentos")
        assertSuggests(CategoryIcon.HOME, "Moradia")
        assertSuggests(CategoryIcon.CAR, "Carro")
        assertSuggests(CategoryIcon.OTHER, "Outros")
        assertSuggests(CategoryIcon.GROCERIES, "Supermercado")
        assertSuggests(CategoryIcon.SUBSCRIPTION, "Assinaturas")
        assertSuggests(CategoryIcon.FOOD, "Alimentação")
        assertSuggests(CategoryIcon.HEALTH, "Saúde")
        assertSuggests(CategoryIcon.SALARY, "Salário")
        assertSuggests(CategoryIcon.WORK, "Freelance")
        assertSuggests(CategoryIcon.REFUND, "Reembolso")
        assertSuggests(CategoryIcon.YIELD, "Rendimentos")
    }

    @Test
    fun englishNamesOfTheDefaultCategories() {
        assertSuggests(CategoryIcon.BILL, "Payments")
        assertSuggests(CategoryIcon.HOME, "Housing")
        assertSuggests(CategoryIcon.CAR, "Car")
        assertSuggests(CategoryIcon.OTHER, "Other")
        assertSuggests(CategoryIcon.GROCERIES, "Groceries")
        assertSuggests(CategoryIcon.SUBSCRIPTION, "Subscriptions")
        assertSuggests(CategoryIcon.FOOD, "Food")
        assertSuggests(CategoryIcon.HEALTH, "Health")
        assertSuggests(CategoryIcon.SALARY, "Salary")
        assertSuggests(CategoryIcon.WORK, "Freelance")
        assertSuggests(CategoryIcon.REFUND, "Reimbursement")
        assertSuggests(CategoryIcon.YIELD, "Yields")
    }

    @Test
    fun everyOtherIconIsReachableByName() {
        assertSuggests(CategoryIcon.PET, "Pet", "Pets", "Veterinário", "Pet shop")
        assertSuggests(CategoryIcon.COFFEE, "Café", "Padaria", "Coffee")
        assertSuggests(CategoryIcon.FITNESS, "Academia", "Gym")
        assertSuggests(CategoryIcon.EDUCATION, "Educação", "Courses")
        assertSuggests(CategoryIcon.CLOTHING, "Roupas", "Clothing")
        assertSuggests(CategoryIcon.GIFT, "Presentes", "Gifts")
        assertSuggests(CategoryIcon.TRAVEL, "Viagem", "Travel")
        assertSuggests(CategoryIcon.LEISURE, "Lazer", "Leisure")
        assertSuggests(CategoryIcon.INTERNET, "Internet e telefone", "Phone")
        assertSuggests(CategoryIcon.ENERGY, "Energia", "Electricity")
        assertSuggests(CategoryIcon.REPAIR, "Manutenção", "Maintenance")
    }

    @Test
    fun englishWordsInsidePortugueseWordsDoNotSuggestAnIcon() {
        assertSuggests(CategoryIcon.TAG, "Fundo de emergência", "Rentabilidade", "Marketing")
        assertSuggests(CategoryIcon.YIELD, "Interest")
        assertSuggests(CategoryIcon.LEISURE, "Fun")
        assertSuggests(CategoryIcon.HOME, "Rent", "Rental")
        assertSuggests(CategoryIcon.GROCERIES, "Market")
        assertSuggests(CategoryIcon.INTERNET, "Internet")
    }

    @Test
    fun petrolIsNotAPet() {
        assertSuggests(CategoryIcon.CAR, "Petrol")
    }

    @Test
    fun unknownNameFallsBackToTheTag() {
        assertSuggests(CategoryIcon.TAG, "", "Zzz", "123 456", "!!!")
    }

    @Test
    fun storedKnownKeyWinsOverEverything() {
        assertEquals(CategoryIcon.PET, resolveCategoryIcon("pet", DefaultCategory.GROCERIES.key, "Supermercado"))
    }

    @Test
    fun unknownStoredKeyFallsBackToSystemKeyThenNameThenTag() {
        assertEquals(CategoryIcon.GROCERIES, resolveCategoryIcon("from_the_future", DefaultCategory.GROCERIES.key, "x"))
        assertEquals(CategoryIcon.HOME, resolveCategoryIcon("from_the_future", null, "Aluguel"))
        assertEquals(CategoryIcon.TAG, resolveCategoryIcon("from_the_future", null, "Zzz"))
        assertEquals(CategoryIcon.HOME, resolveCategoryIcon(null, null, "Aluguel"))
    }

    @Test
    fun everyDefaultCategoryHasItsOwnIconByKey() {
        DefaultCategory.entries.forEach {
            assertEquals(false, resolveCategoryIcon(null, it.key, "Zzz") == CategoryIcon.TAG, it.key)
        }
    }

    @Test
    fun keysAreUniqueAndLowerCase() {
        assertEquals(24, CategoryIcon.entries.size)
        assertEquals(24, CategoryIcon.entries.map { it.key }.toSet().size)
        CategoryIcon.entries.forEach { assertEquals(it, CategoryIcon.fromKey(it.key)) }
    }
}
