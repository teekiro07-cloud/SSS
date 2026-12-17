package com.example

import android.app.Application
import com.example.data.files.DocumentManager
import com.example.data.local.db.YaseenDatabase
import com.example.data.network.ipp.IppClient
import com.example.data.network.nsd.NetworkDiscoveryEngine
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.print.AndroidPrintFrameworkEngine
import com.example.data.repository.DiagnosticRepository
import com.example.data.repository.LocalBackupManager
import com.example.data.repository.PrintJobRepository
import com.example.data.repository.PrinterRepository

class YaseenPrintApp : Application() {
    lateinit var database: YaseenDatabase
        private set
    lateinit var preferencesRepository: AppPreferencesRepository
        private set
    lateinit var printerRepository: PrinterRepository
        private set
    lateinit var printJobRepository: PrintJobRepository
        private set
    lateinit var diagnosticRepository: DiagnosticRepository
        private set
    lateinit var documentManager: DocumentManager
        private set
    lateinit var ippClient: IppClient
        private set
    lateinit var androidPrintEngine: AndroidPrintFrameworkEngine
        private set
    lateinit var networkDiscoveryEngine: NetworkDiscoveryEngine
        private set
    lateinit var localBackupManager: LocalBackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = YaseenDatabase.create(this)
        preferencesRepository = AppPreferencesRepository(this)
        printerRepository = PrinterRepository(database.printerDao())
        printJobRepository = PrintJobRepository(database.printJobDao())
        diagnosticRepository = DiagnosticRepository(database.diagnosticLogDao())
        documentManager = DocumentManager(this, diagnosticRepository)
        documentManager.cleanupTempFiles()
        ippClient = IppClient(this, documentManager, diagnosticRepository)
        androidPrintEngine = AndroidPrintFrameworkEngine(this, documentManager, diagnosticRepository)
        networkDiscoveryEngine = NetworkDiscoveryEngine(this, diagnosticRepository)
        localBackupManager = LocalBackupManager(
            context = this,
            printerRepository = printerRepository,
            printJobRepository = printJobRepository,
            preferencesRepository = preferencesRepository,
            diagnosticRepository = diagnosticRepository
        )
    }
}
