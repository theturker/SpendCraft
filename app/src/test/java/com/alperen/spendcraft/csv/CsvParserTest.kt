package com.alperen.spendcraft.csv

import com.alperen.spendcraft.core.model.Money
import com.alperen.spendcraft.core.model.Transaction
import com.alperen.spendcraft.core.model.TransactionType
import com.alperen.spendcraft.domain.csv.CsvExporter
import com.alperen.spendcraft.domain.csv.CsvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CsvParserTest {

    private val csvParser = CsvParser()
    private val csvExporter = CsvExporter()

    @Test
    fun `gecerli CSV dogru sekilde ayristirilir`() {
        val csvContent = """
            Date,Amount,Description,Category,Type
            2024-01-15,25.50,Coffee,Food,Gider
            2024-01-16,3000.00,Salary,Income,Gelir
        """.trimIndent()

        val result = csvParser.parseTransactions(csvContent)

        assertEquals(2, result.size)

        val expense = result[0]
        assertEquals(2550L, expense.amount)
        assertEquals("Coffee", expense.description)
        assertEquals("Food", expense.category)
        assertEquals(false, expense.isIncome)

        val income = result[1]
        assertEquals(300000L, income.amount)
        assertEquals("Salary", income.description)
        assertEquals(true, income.isIncome)
    }

    /**
     * CsvExporter basligi "Type" yaziyor; ayristirici ise yalnizca kucuk harfli
     * "type" anahtarina bakiyordu. Sonuc: disari aktarilip geri alinan her gelir
     * gider olarak isaretleniyordu.
     */
    @Test
    fun `Type basligindaki gelir degeri taninir`() {
        val csvContent = """
            Date,Amount,Description,Category,Type
            2024-01-16,3000.00,Maas,Maas,Gelir
        """.trimIndent()

        val result = csvParser.parseTransactions(csvContent)

        assertEquals(1, result.size)
        assertTrue("Gelir satiri income olarak ayristirilmali", result[0].isIncome)
    }

    /**
     * Turkce yerel ayarda String.format("%.2f") ondalik ayraci olarak virgul
     * uretiyordu; virgul CSV ayraci oldugu icin satir fazladan bir alana bolunuyor
     * ve iceri aktarmada tamamen atlaniyordu.
     */
    @Test
    fun `disa aktarilan CSV Turkce yerel ayarda da geri okunabilir`() {
        val defaultLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("tr", "TR"))

            val transactions = listOf(
                Transaction(
                    id = 1L,
                    amount = Money(2550L),
                    timestampUtcMillis = 1705276800000L, // 2024-01-15
                    note = "Kahve",
                    categoryId = null,
                    accountId = null,
                    type = TransactionType.EXPENSE
                ),
                Transaction(
                    id = 2L,
                    amount = Money(300000L),
                    timestampUtcMillis = 1705363200000L, // 2024-01-16
                    note = "Maas",
                    categoryId = null,
                    accountId = null,
                    type = TransactionType.INCOME
                )
            )

            val csv = csvExporter.exportTransactions(transactions)
            val parsed = csvParser.parseTransactions(csv)

            assertEquals("Disa aktarilan her satir geri okunabilmeli", 2, parsed.size)
            assertEquals(2550L, parsed[0].amount)
            assertEquals(false, parsed[0].isIncome)
            assertEquals(300000L, parsed[1].amount)
            assertEquals(true, parsed[1].isIncome)
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `bozuk satirlar atlanir gecerli olanlar korunur`() {
        val csvContent = """
            Date,Amount,Description,Category,Type
            2024-01-15,25.50,Coffee,Food,Gider
            bozuk-satir
            2024-01-16,10.00,Tea,Food,Gider
        """.trimIndent()

        val result = csvParser.parseTransactions(csvContent)

        assertEquals(2, result.size)
    }

    @Test
    fun `tirnak icindeki virgul alan ayraci sayilmaz`() {
        val csvContent = """
            Date,Amount,Description,Category,Type
            2024-01-15,25.50,"Kahve, sutlu",Food,Gider
        """.trimIndent()

        val result = csvParser.parseTransactions(csvContent)

        assertEquals(1, result.size)
        assertEquals("Kahve, sutlu", result[0].description)
    }
}
