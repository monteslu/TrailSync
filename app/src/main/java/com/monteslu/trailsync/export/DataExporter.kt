package com.monteslu.trailsync.export

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.monteslu.trailsync.data.MetadataEntry
import com.monteslu.trailsync.data.Session
import com.monteslu.trailsync.data.SessionExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileWriter
import java.time.Instant
import java.time.ZoneId

class DataExporter(private val context: Context) {
    private val TAG = "DataExporter"
    
    suspend fun exportSession(
        session: Session,
        metadata: List<MetadataEntry>,
        formats: Set<ExportFormat>
    ): ExportResult = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.getExternalFilesDir(null), "exports")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            
            val sessionDir = File(exportDir, session.sessionId)
            if (!sessionDir.exists()) {
                sessionDir.mkdirs()
            }
            
            val exportedFiles = mutableListOf<File>()
            
            if (ExportFormat.JSON in formats) {
                val jsonFile = exportAsJson(session, metadata, sessionDir)
                if (jsonFile != null) exportedFiles.add(jsonFile)
            }
            
            if (ExportFormat.CSV in formats) {
                val csvFile = exportAsCsv(session, metadata, sessionDir)
                if (csvFile != null) exportedFiles.add(csvFile)
            }
            
            if (ExportFormat.GPX in formats) {
                val gpxFile = exportAsGpx(session, metadata, sessionDir)
                if (gpxFile != null) exportedFiles.add(gpxFile)
            }
            
            if (ExportFormat.KML in formats) {
                val kmlFile = exportAsKml(session, metadata, sessionDir)
                if (kmlFile != null) exportedFiles.add(kmlFile)
            }
            
            ExportResult.Success(exportedFiles)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting session", e)
            ExportResult.Error(e.message ?: "Unknown error")
        }
    }
    
    private fun exportAsJson(
        session: Session,
        metadata: List<MetadataEntry>,
        exportDir: File
    ): File? {
        return try {
            val sessionExport = SessionExport(
                sessionId = session.sessionId,
                sessionName = session.sessionName,
                startTime = session.startTime,
                endTime = session.endTime,
                goProSyncOffset = session.goProSyncOffset,
                goProFiles = session.goProFiles.split(",").filter { it.isNotBlank() },
                logFrequency = session.logFrequency,
                metadata = metadata
            )
            
            val gson = GsonBuilder()
                .setPrettyPrinting()
                .create()
            
            val jsonFile = File(exportDir, "${session.sessionName}_metadata.json")
            FileWriter(jsonFile).use { writer ->
                gson.toJson(sessionExport, writer)
            }
            
            Log.d(TAG, "Exported JSON: ${jsonFile.absolutePath}")
            jsonFile
            
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting JSON", e)
            null
        }
    }
    
    private fun exportAsCsv(
        session: Session,
        metadata: List<MetadataEntry>,
        exportDir: File
    ): File? {
        return try {
            val csvFile = File(exportDir, "${session.sessionName}_metadata.csv")
            FileWriter(csvFile).use { writer ->
                // Write header
                writer.append("Timestamp,Lat,Lon,Alt,GPS_Time,Temperature,Weather_Time,GoProFile,GoPro_Time,Speed,Accuracy\n")
                
                // Write data rows
                metadata.forEach { entry ->
                    writer.append("${entry.timestamp},")
                    writer.append("${entry.latitude ?: ""},")
                    writer.append("${entry.longitude ?: ""},")
                    writer.append("${entry.altitude ?: ""},")
                    writer.append("${entry.gpsTimestamp ?: ""},")
                    writer.append("${entry.weatherTemperature ?: ""},")
                    writer.append("${entry.weatherFetchedAt ?: ""},")
                    writer.append("${entry.goProFilename ?: ""},")
                    writer.append("${entry.goProTimestamp ?: ""},")
                    writer.append("${entry.speed ?: ""},")
                    writer.append("${entry.accuracy ?: ""}\n")
                }
            }
            
            Log.d(TAG, "Exported CSV: ${csvFile.absolutePath}")
            csvFile
            
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting CSV", e)
            null
        }
    }
    
    private fun exportAsGpx(
        session: Session,
        metadata: List<MetadataEntry>,
        exportDir: File
    ): File? {
        return try {
            val validPoints = metadata.filter { entry ->
                entry.latitude != null && entry.longitude != null && 
                entry.latitude != 0.0 && entry.longitude != 0.0
            }
            
            if (validPoints.isNotEmpty()) {
                val gpxFile = File(exportDir, "${session.sessionName}_track.gpx")
                FileWriter(gpxFile).use { writer ->
                    writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                    writer.append("<gpx version=\"1.1\" creator=\"TrailSync Android\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
                    writer.append("<trk>\n")
                    writer.append("<name>${session.sessionName}</name>\n")
                    writer.append("<trkseg>\n")
                    
                    validPoints.forEach { entry ->
                        writer.append("<trkpt lat=\"${entry.latitude}\" lon=\"${entry.longitude}\">\n")
                        entry.altitude?.let { alt ->
                            writer.append("<ele>$alt</ele>\n")
                        }
                        writer.append("<time>${java.time.Instant.ofEpochMilli(entry.timestamp)}</time>\n")
                        entry.speed?.let { speed ->
                            writer.append("<extensions>\n")
                            writer.append("<speed>$speed</speed>\n")
                            writer.append("</extensions>\n")
                        }
                        writer.append("</trkpt>\n")
                    }
                    
                    writer.append("</trkseg>\n")
                    writer.append("</trk>\n")
                    writer.append("</gpx>\n")
                }
                
                Log.d(TAG, "Exported GPX: ${gpxFile.absolutePath}")
                gpxFile
            } else {
                Log.w(TAG, "No valid GPS points for GPX export")
                null
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting GPX", e)
            null
        }
    }
    
    private fun exportAsKml(
        session: Session,
        metadata: List<MetadataEntry>,
        exportDir: File
    ): File? {
        return try {
            val kmlFile = File(exportDir, "${session.sessionName}_track.kml")
            FileWriter(kmlFile).use { writer ->
                writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                writer.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
                writer.append("<Document>\n")
                writer.append("<name>${session.sessionName}</name>\n")
                writer.append("<description>TrailSync recording session</description>\n")
                
                // Add placemark for track
                writer.append("<Placemark>\n")
                writer.append("<name>${session.sessionName} Track</name>\n")
                writer.append("<LineString>\n")
                writer.append("<coordinates>\n")
                
                // Add coordinates
                metadata.forEach { entry ->
                    if (entry.latitude != null && entry.longitude != null && 
                        entry.latitude != 0.0 && entry.longitude != 0.0) {
                        val altitude = entry.altitude ?: 0.0
                        writer.append("${entry.longitude},${entry.latitude},$altitude\n")
                    }
                }
                
                writer.append("</coordinates>\n")
                writer.append("</LineString>\n")
                writer.append("</Placemark>\n")
                
                // Add waypoints for significant points
                val significantPoints = metadata.filterIndexed { index, _ ->
                    index % 100 == 0 // Every 100th point (every 5 seconds at 20Hz)
                }
                
                significantPoints.forEach { entry ->
                    if (entry.latitude != null && entry.longitude != null && 
                        entry.latitude != 0.0 && entry.longitude != 0.0) {
                        
                        writer.append("<Placemark>\n")
                        writer.append("<name>Point ${entry.timestamp}</name>\n")
                        writer.append("<description>")
                        writer.append("Time: ${java.util.Date(entry.timestamp)}\n")
                        entry.speed?.let { writer.append("Speed: ${"%.1f".format(it * 2.237)} mph\n") }
                        writer.append("</description>\n")
                        writer.append("<Point>\n")
                        writer.append("<coordinates>${entry.longitude},${entry.latitude},${entry.altitude ?: 0.0}</coordinates>\n")
                        writer.append("</Point>\n")
                        writer.append("</Placemark>\n")
                    }
                }
                
                writer.append("</Document>\n")
                writer.append("</kml>\n")
            }
            
            Log.d(TAG, "Exported KML: ${kmlFile.absolutePath}")
            kmlFile
            
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting KML", e)
            null
        }
    }
}

enum class ExportFormat {
    JSON, CSV, GPX, KML
}

sealed class ExportResult {
    data class Success(val files: List<File>) : ExportResult()
    data class Error(val message: String) : ExportResult()
}