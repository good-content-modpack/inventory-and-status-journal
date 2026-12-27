package com.goodcontent.journalreview;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** The runner publishes a complete request by atomic rename inside its isolated review directory. */
final class ReviewCommands {
    private static final int MAX_COMMAND_BYTES = 512;
    private ReviewCommands() {}

    static Path root(String configured) throws IOException {
        if (configured == null || configured.isBlank()) throw new IllegalArgumentException("missing review directory");
        Path path = Path.of(configured).toRealPath();
        if (!Files.isDirectory(path) || !Files.isWritable(path)) throw new IOException("review directory is not writable");
        return path;
    }

    static String claim(Path root, String side) throws IOException {
        Path request = root.resolve(side + ".request");
        if (!Files.isRegularFile(request, LinkOption.NOFOLLOW_LINKS)) return null;
        Path claimed = Files.createTempFile(root, side + "-claim-", ".tmp");
        try {
            try { Files.move(request, claimed, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (NoSuchFileException alreadyClaimed) { return null; }
            try (var input = Files.newInputStream(claimed, LinkOption.NOFOLLOW_LINKS)) {
                byte[] command = input.readNBytes(MAX_COMMAND_BYTES + 1);
                if (command.length > MAX_COMMAND_BYTES) throw new IOException("review request too long");
                String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(command)).toString().trim();
                if (text.isEmpty() || text.lines().count() != 1) throw new IOException("expected one nonempty review command");
                return text;
            }
        } finally { Files.deleteIfExists(claimed); }
    }

    static boolean captureName(String name) { return name.matches("[a-zA-Z0-9_-]{1,80}"); }

    static void write(Path root, String name, String value) throws IOException {
        Path pending = Files.createTempFile(root, "review-", ".tmp");
        try {
            Files.writeString(pending, value);
            Files.move(pending, root.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(pending); }
    }
}
