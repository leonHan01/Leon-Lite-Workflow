package com.leon.workflow.service;

import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

@Service
public class MusicMediaService {
    private static final long MAX_BYTES = 32L * 1024 * 1024;
    private static final int MAX_COUNT = 256;
    private final Path root;
    private final MusicLibraryService library;
    private final ObjectMapper json;

    public record Entry(String kind, String id, String name, long size, String sha256) {}
    public record Content(Entry entry, Path file) {}

    public MusicMediaService(MusicLibraryService library, ObjectMapper json,
                             @Value("${leon.music.directory:./data/music}") String root) {
        this.library = library;
        this.json = json;
        this.root = Path.of(root).toAbsolutePath().normalize().resolve(".media");
    }

    public synchronized List<Entry> list(UUID trackId) throws IOException {
        library.get(trackId.toString());
        return entries(trackId);
    }

    public synchronized Content content(UUID trackId, String kind, String id, String sha256) throws IOException {
        library.get(trackId.toString());
        validateKey(kind, id, sha256);
        Path directory = directory(trackId, kind, id);
        Entry entry = read(directory);
        if (entry == null || !entry.sha256().equals(sha256)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return new Content(entry, directory.resolve(sha256));
    }

    public synchronized void put(UUID trackId, String kind, String id, String name, String sha256,
                                 long size, InputStream body) throws IOException {
        library.get(trackId.toString());
        validateKey(kind, id, sha256);
        if (size < 1 || size > MAX_BYTES || name.isBlank() || name.equals(".") || name.equals("..")
                || name.getBytes(StandardCharsets.UTF_8).length > 240 || name.indexOf('/') >= 0
                || name.indexOf(92) >= 0 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw invalid("附件名称或大小无效");
        }
        Path directory = directory(trackId, kind, id);
        Entry previous = read(directory);
        if (previous == null && entries(trackId).size() >= MAX_COUNT) throw invalid("每首歌曲最多保存 256 个附件");
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".upload-", ".part");
        Path manifest = Files.createTempFile(directory, ".manifest-", ".part");
        Path target = directory.resolve(sha256);
        try {
            MessageDigest hash = digest();
            try (OutputStream output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[64 * 1024];
                long remaining = size;
                while (remaining > 0) {
                    int read = body.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                    if (read < 0) throw invalid("附件长度不符");
                    output.write(buffer, 0, read);
                    hash.update(buffer, 0, read);
                    remaining -= read;
                }
            }
            if (body.read() != -1 || !HexFormat.of().formatHex(hash.digest()).equals(sha256)) {
                throw invalid("附件长度或校验和不符");
            }
            json.writeValue(manifest.toFile(), new Entry(kind, id, name, size, sha256));
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            Files.move(manifest, directory.resolve("entry.json"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
            Files.deleteIfExists(manifest);
        }
        if (previous != null && !previous.sha256().equals(sha256)) Files.deleteIfExists(directory.resolve(previous.sha256()));
    }

    public synchronized void removeTrack(String trackId) throws IOException {
        Path directory = root.resolve(UUID.fromString(trackId).toString());
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    private List<Entry> entries(UUID trackId) throws IOException {
        List<Entry> entries = new ArrayList<>();
        for (String kind : List.of("image", "narration")) {
            Path directory = root.resolve(trackId.toString()).resolve(kind);
            if (!Files.isDirectory(directory)) continue;
            try (var items = Files.newDirectoryStream(directory, path -> path.getFileName().toString().matches("[0-9a-f]{64}"))) {
                for (Path item : items) {
                    Entry entry = read(item);
                    if (entry != null) entries.add(entry);
                }
            }
        }
        entries.sort(Comparator.comparing(Entry::kind).thenComparing(Entry::name).thenComparing(Entry::id));
        return entries;
    }

    private Entry read(Path directory) throws IOException {
        Path manifest = directory.resolve("entry.json");
        if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)) return null;
        Entry entry = json.readValue(manifest.toFile(), Entry.class);
        validateKey(entry.kind(), entry.id(), entry.sha256());
        Path file = directory.resolve(entry.sha256());
        return Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) == entry.size() ? entry : null;
    }

    private Path directory(UUID trackId, String kind, String id) {
        return root.resolve(trackId.toString()).resolve(kind).resolve(id);
    }

    private static void validateKey(String kind, String id, String hash) {
        if (!(kind.equals("image") || kind.equals("narration")) || !id.matches("[0-9a-f]{64}")
                || !hash.matches("[0-9a-f]{64}") || (kind.equals("image") && !id.equals(hash))) throw invalid("附件标识无效");
    }

    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
