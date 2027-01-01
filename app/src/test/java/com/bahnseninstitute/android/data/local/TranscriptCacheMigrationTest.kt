package com.bahnseninstitute.android.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.sql.DriverManager

class TranscriptCacheMigrationTest {
    @Test
    fun migrationVersionsBumpThreeToFour() {
        assertThat(AppDatabase.MIGRATION_3_4.startVersion).isEqualTo(3)
        assertThat(AppDatabase.MIGRATION_3_4.endVersion).isEqualTo(4)
        assertThat(AppDatabase.TRANSCRIPT_CACHE_INVALIDATION_SQL).isEqualTo("DELETE FROM transcript_cache")
        assertThat(AppDatabase.MIGRATION_4_5.startVersion).isEqualTo(4)
        assertThat(AppDatabase.MIGRATION_4_5.endVersion).isEqualTo(5)
    }

    @Test
    fun invalidationDeletesTranscriptCacheWithoutTouchingProgressOrOffline() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE transcript_cache (
                        mp3Path TEXT NOT NULL PRIMARY KEY,
                        srtText TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        sourceUrl TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE playback_progress (
                        mp3Path TEXT NOT NULL PRIMARY KEY,
                        positionMs INTEGER NOT NULL,
                        durationMs INTEGER NOT NULL,
                        completed INTEGER NOT NULL,
                        lastPlayedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE offline_media (
                        mp3Path TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        seriesName TEXT NOT NULL,
                        pinned INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL,
                        expiresAt INTEGER,
                        sizeBytes INTEGER NOT NULL,
                        audioPath TEXT NOT NULL,
                        srtPath TEXT,
                        audioVersion TEXT NOT NULL,
                        pending INTEGER NOT NULL,
                        downloadPercent INTEGER NOT NULL,
                        lastAccessAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute(
                    "INSERT INTO transcript_cache VALUES ('a.mp3', 'poisoned srt', 1, 'https://cdn.example/v2/audio/a.srt')",
                )
                st.execute(
                    "INSERT INTO playback_progress VALUES ('a.mp3', 12345, 60000, 0, 99)",
                )
                st.execute(
                    """
                    INSERT INTO offline_media VALUES (
                        'a.mp3', 'A', 'Series', 1, 10, NULL, 100,
                        '/data/audio.mp3', '/data/transcript.srt', 'rendered', 0, 100, 10
                    )
                    """.trimIndent(),
                )

                st.execute(AppDatabase.TRANSCRIPT_CACHE_INVALIDATION_SQL)

                conn.prepareStatement("SELECT COUNT(*) FROM transcript_cache").use { ps ->
                    ps.executeQuery().use { rs ->
                        rs.next()
                        assertThat(rs.getInt(1)).isEqualTo(0)
                    }
                }
                conn.prepareStatement("SELECT positionMs FROM playback_progress WHERE mp3Path = 'a.mp3'").use { ps ->
                    ps.executeQuery().use { rs ->
                        assertThat(rs.next()).isTrue()
                        assertThat(rs.getLong(1)).isEqualTo(12345L)
                    }
                }
                conn.prepareStatement(
                    "SELECT pinned, audioVersion, audioPath FROM offline_media WHERE mp3Path = 'a.mp3'",
                ).use { ps ->
                    ps.executeQuery().use { rs ->
                        assertThat(rs.next()).isTrue()
                        assertThat(rs.getInt(1)).isEqualTo(1)
                        assertThat(rs.getString(2)).isEqualTo("rendered")
                        assertThat(rs.getString(3)).isEqualTo("/data/audio.mp3")
                    }
                }
            }
        }
    }
}
