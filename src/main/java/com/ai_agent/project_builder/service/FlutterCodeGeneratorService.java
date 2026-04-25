package com.ai_agent.project_builder.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

@Service
public class FlutterCodeGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(FlutterCodeGeneratorService.class);

    private final String TEMPLATE_PATH = "/Users/ravindra_achanta/supabase_app"; 
    private final String OUTPUT_DIR = "generated_projects/";

    public String generateFullProject(Map<String, Object> aiResponse) {
        String projectName = aiResponse.getOrDefault("projectName", "generated_app").toString();
        Path targetPath = Paths.get(OUTPUT_DIR + projectName);

        try {
            log.info("🚀 Starting Flutter project generation for: {}", projectName);

            // 1. Validate Template Path
            Path templateDir = Paths.get(TEMPLATE_PATH);
            if (!Files.exists(templateDir)) {
                log.error("❌ Template directory not found at: {}", TEMPLATE_PATH);
                throw new FileNotFoundException("Base template not found at " + TEMPLATE_PATH);
            }

            // 2. Prepare Output Directory
            if (!Files.exists(Paths.get(OUTPUT_DIR))) {
                Files.createDirectories(Paths.get(OUTPUT_DIR));
                log.info("📁 Created output base directory: {}", OUTPUT_DIR);
            }

            // 3. Copy Skeleton
            log.info("📂 Copying skeleton from {} to {}", TEMPLATE_PATH, targetPath);
            copyFolder(templateDir, targetPath);

            // 4. Extract and Write Flutter Files
            List<Map<String, String>> flutterFiles = (List<Map<String, String>>) aiResponse.get("flutterFiles");

            if (flutterFiles == null || flutterFiles.isEmpty()) {
                log.warn("⚠️ No flutterFiles found in AI response. Generating skeleton only.");
            } else {
                for (Map<String, String> fileData : flutterFiles) {
                    writeFile(targetPath, fileData);
                }
            }

            // 5. Zip the project
            log.info("📦 Zipping project...");
            String zipFileName = zipProject(targetPath, projectName);
            
            log.info("✅ Project generation complete: {}", zipFileName);
            return zipFileName;

        } catch (Exception e) {
            log.error("❌ Critical error during project generation: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to generate Flutter project: " + e.getMessage());
        }
    }

    private void writeFile(Path targetPath, Map<String, String> fileData) throws IOException {
        String relativePath = fileData.get("path");
        String content = fileData.get("content");

        if (relativePath == null || content == null) {
            log.warn("Skipping a file due to missing path or content in AI response.");
            return;
        }

        Path filePath = targetPath.resolve(relativePath);
        
        // Security Check: Ensure AI isn't trying to write outside the project folder
        if (!filePath.normalize().startsWith(targetPath.normalize())) {
            log.error("🚨 Security Warning: AI tried to write outside target directory: {}", relativePath);
            return;
        }

        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, content);
        log.debug("📝 Injected file: {}", relativePath);
    }

    private void copyFolder(Path source, Path target) throws IOException {
        try (var stream = Files.walk(source)) {
            stream.forEach(path -> {
                try {
                    Path dest = target.resolve(source.relativize(path));
                    if (Files.isDirectory(path)) {
                        if (!Files.exists(dest)) Files.createDirectories(dest);
                    } else {
                        Files.copy(path, dest, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    private String zipProject(Path sourcePath, String projectName) throws IOException {
        String zipFileName = OUTPUT_DIR + projectName + ".zip";
        File zipFile = new File(zipFileName);

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
            Files.walk(sourcePath)
                .filter(path -> !Files.isDirectory(path))
                .forEach(path -> {
                    ZipEntry zipEntry = new ZipEntry(sourcePath.relativize(path).toString());
                    try {
                        zos.putNextEntry(zipEntry);
                        Files.copy(path, zos);
                        zos.closeEntry();
                    } catch (IOException e) {
                        log.error("Error adding file to zip: {}", path, e);
                    }
                });
        }
        return zipFileName;
    }
}