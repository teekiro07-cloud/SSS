package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.DiscoverySource
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintPath
import com.example.domain.model.PrinterProtocol

class YaseenDbConverters {
    @TypeConverter fun fromPrinterProtocol(value: PrinterProtocol): String = value.name
    @TypeConverter fun toPrinterProtocol(value: String): PrinterProtocol =
        runCatching { PrinterProtocol.valueOf(value) }.getOrDefault(PrinterProtocol.IPP)

    @TypeConverter fun fromDiscoverySource(value: DiscoverySource): String = value.name
    @TypeConverter fun toDiscoverySource(value: String): DiscoverySource =
        runCatching { DiscoverySource.valueOf(value) }.getOrDefault(DiscoverySource.MANUAL)

    @TypeConverter fun fromConnectionStatus(value: ConnectionStatus): String = value.name
    @TypeConverter fun toConnectionStatus(value: String): ConnectionStatus =
        runCatching { ConnectionStatus.valueOf(value) }.getOrDefault(ConnectionStatus.NOT_TESTED)

    @TypeConverter fun fromPrintPath(value: PrintPath): String = value.name
    @TypeConverter fun toPrintPath(value: String): PrintPath =
        runCatching { PrintPath.valueOf(value) }.getOrDefault(PrintPath.ANDROID_PRINT_FRAMEWORK)

    @TypeConverter fun fromPrintJobStatus(value: PrintJobStatus): String = value.name
    @TypeConverter fun toPrintJobStatus(value: String): PrintJobStatus =
        runCatching { PrintJobStatus.valueOf(value) }.getOrDefault(PrintJobStatus.UNKNOWN)

    @TypeConverter fun fromLogLevel(value: LogLevel): String = value.name
    @TypeConverter fun toLogLevel(value: String): LogLevel =
        runCatching { LogLevel.valueOf(value) }.getOrDefault(LogLevel.INFO)

    @TypeConverter fun fromLogCategory(value: LogCategory): String = value.name
    @TypeConverter fun toLogCategory(value: String): LogCategory =
        runCatching { LogCategory.valueOf(value) }.getOrDefault(LogCategory.STORAGE)
}

@Database(
    entities = [
        SavedPrinterEntity::class,
        PrintJobEntity::class,
        DiagnosticLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(YaseenDbConverters::class)
abstract class YaseenDatabase : RoomDatabase() {
    abstract fun printerDao(): PrinterDao
    abstract fun printJobDao(): PrintJobDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao

    companion object {
        const val DB_NAME = "yaseen_print.db"

        fun create(context: Context): YaseenDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                YaseenDatabase::class.java,
                DB_NAME
            ).build()
    }
}
