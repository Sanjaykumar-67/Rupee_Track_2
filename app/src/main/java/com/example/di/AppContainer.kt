package com.example.di

import android.content.Context
import com.example.data.local.database.RupeeTrackDatabase
import com.example.data.local.preferences.AppPreferencesDataStore
import com.example.data.parser.BankSenderClassifier
import com.example.data.parser.CanaraBankSmsParser
import com.example.data.parser.IndianBankSmsParser
import com.example.data.parser.RefundMatcher
import com.example.data.parser.UnrecognizedAlertProcessor
import com.example.data.repository.BudgetRepository
import com.example.data.repository.TransactionRepository
import com.example.data.sms.SmsImportCoordinator
import com.example.data.sms.SmsInboxScanner

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val database: RupeeTrackDatabase = RupeeTrackDatabase.getInstance(appContext)
  val preferences: AppPreferencesDataStore = AppPreferencesDataStore(appContext)

  val senderClassifier: BankSenderClassifier = BankSenderClassifier()
  val canaraParser: CanaraBankSmsParser = CanaraBankSmsParser()
  val indianParser: IndianBankSmsParser = IndianBankSmsParser()
  val smsInboxScanner: SmsInboxScanner = SmsInboxScanner(appContext, senderClassifier)

  val transactionRepository: TransactionRepository = TransactionRepository(
    transactionDao = database.transactionDao(),
    bankAccountDao = database.bankAccountDao(),
    categoryDao = database.categoryDao(),
    importStateDao = database.smsImportStateDao(),
    alertDao = database.unrecognizedAlertDao(),
    errorLogDao = database.processingErrorLogDao()
  )

  val budgetRepository: BudgetRepository = BudgetRepository(
    dailyBudgetDao = database.dailyBudgetDao(),
    preferences = preferences
  )

  val smsImportCoordinator: SmsImportCoordinator = SmsImportCoordinator(
    database = database,
    smsInboxScanner = smsInboxScanner,
    senderClassifier = senderClassifier,
    canaraParser = canaraParser,
    indianParser = indianParser,
    refundMatcher = RefundMatcher(database.transactionDao()),
    unrecognizedAlertProcessor = UnrecognizedAlertProcessor(database.unrecognizedAlertDao()),
    preferences = preferences
  )
}
