package dev.aero.client.hud;

import dev.aero.client.Browser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/**
 * Reads the track any Windows app (Spotify, browsers, Apple Music, VLC, ...) publishes to the system media controls,
 * through one long-running PowerShell process. It prints tab separated lines ("T" track every second, "A" cover when
 * the track changes) and takes one letter commands on its input. Windows only; does nothing elsewhere.
 */
public final class MediaSession {
    private static final String SCRIPT = String.join("\n",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
            "$g = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
            "function Await($task, $type) { $m = $g.MakeGenericMethod($type); $t = $m.Invoke($null, @($task)); $t.Wait(-1) | Out-Null; $t.Result }",
            "[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]",
            "[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType=WindowsRuntime]",
            "[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType=WindowsRuntime]",
            "$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])",
            "$in = New-Object IO.StreamReader([Console]::OpenStandardInput())",
            "$rd = $in.ReadLineAsync()",
            "$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 }",
            "$last = ''; $lastArt = ''; $n = 0",
            "while ($true) {",
            "  if ($rd.IsCompleted) {",
            "    $cmd = $rd.Result; if ($null -eq $cmd) { exit }", // the game is gone
            "    $s = $last; if (-not $s) { $s = $mgr.GetCurrentSession() }",
            "    try { if ($s) { switch ($cmd) {",
            "      'P' { [void](Await ($s.TryTogglePlayPauseAsync()) ([bool])) }",
            "      'N' { [void](Await ($s.TrySkipNextAsync()) ([bool])) }",
            "      'B' { [void](Await ($s.TrySkipPreviousAsync()) ([bool])) } } } } catch {}",
            "    $rd = $in.ReadLineAsync(); $n = 0",
            "  }",
            "  if ($n % 5 -eq 0) {",
            "    $out = 'T'",
            "    try {",
            "      $pick = $null",
            "      foreach ($s in $mgr.GetSessions()) { if ($s.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing') { $pick = $s; break } }",
            "      if ($pick) {",
            "        $last = $pick",
            "        $p = Await ($pick.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])",
            "        $t = $pick.GetTimelineProperties()",
            // apps only report the position now and then, so the time since that report is added
            "        $age = ([DateTimeOffset]::Now - $t.LastUpdatedTime).TotalMilliseconds; if ($age -lt 0 -or $age -gt 7200000) { $age = 0 }",
            "        $artist = $p.Artist -replace \"[`t`r`n]\", ' '; $title = $p.Title -replace \"[`t`r`n]\", ' '",
            "        $out = 'T' + \"`t\" + [long]($t.Position.TotalMilliseconds + $age) + \"`t\" + [long]$t.EndTime.TotalMilliseconds + \"`t\" + $artist + \"`t\" + $title",
            "        $id = $artist + \"`t\" + $title",
            "        if ($id -ne $lastArt -and $p.Thumbnail) {",
            "          $lastArt = $id",
            "          try {",
            "            $st = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])",
            "            $ns = $asStream.Invoke($null, @($st)); $ms = New-Object IO.MemoryStream; $ns.CopyTo($ms)",
            "            [Console]::Out.WriteLine('A' + \"`t\" + [Convert]::ToBase64String($ms.ToArray()) + \"`t\" + $id)",
            "          } catch { [Console]::Out.WriteLine('A') }",
            "        }",
            "      }",
            "    } catch {}",
            "    [Console]::Out.WriteLine($out); [Console]::Out.Flush()",
            "  }",
            "  $n++; Start-Sleep -Milliseconds 200",
            "}");

    /** position is the one at the time {@code at}; duration 0 = the app does not tell. */
    public record Track(String artist, String title, long position, long duration, long at) {
        public long now() {
            long p = position + System.currentTimeMillis() - at;
            return duration > 0 ? Math.min(p, duration) : p;
        }

        public String id() {
            return artist + "\t" + title;
        }
    }

    private static Process proc;
    private static volatile Track track;
    private static volatile String artId = "";
    public static final Identifier ART = Identifier.of("aero", "music_art");

    private MediaSession() {}

    /** What is playing right now, or null. */
    public static Track track() {
        return track;
    }

    /** True when ART holds the cover of this track. */
    public static boolean hasArt(Track t) {
        return t != null && artId.equals(t.id());
    }

    /** P play / pause, N next, B previous. */
    public static void command(char c) {
        ensureStarted();
        Process p = proc;
        if (p == null) {
            return;
        }
        try {
            OutputStream out = p.getOutputStream();
            out.write((c + "\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
        } catch (Exception ignored) {
        }
    }

    public static synchronized void ensureStarted() {
        if (proc != null && proc.isAlive()) {
            return;
        }
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            return;
        }
        try {
            Path file = Files.createTempFile("aero_media", ".ps1");
            file.toFile().deleteOnExit();
            Files.writeString(file, SCRIPT, StandardCharsets.UTF_8);
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", file.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            proc = p;
            Runtime.getRuntime().addShutdownHook(new Thread(p::destroyForcibly));
            Thread reader = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = in.readLine()) != null) {
                        read(line);
                    }
                } catch (Exception ignored) {
                }
                track = null;
            }, "aero-media");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception ignored) {
        }
    }

    public static synchronized void stop() {
        if (proc != null) {
            proc.destroyForcibly();
            proc = null;
            track = null;
            artId = "";
        }
    }

    private static void read(String line) {
        String[] f = line.split("\t", -1);
        if (f[0].equals("A")) {
            if (f.length == 4) {
                art(f[1], f[2] + "\t" + f[3]);
            }
            return;
        }
        track = parse(f, System.currentTimeMillis());
    }

    static Track parse(String[] f, long now) {
        if (f.length != 5 || !f[0].equals("T") || f[4].isBlank()) {
            return null;
        }
        try {
            return new Track(f[3].trim(), f[4].trim(), Math.max(0, Long.parseLong(f[1])), Math.max(0, Long.parseLong(f[2])), now);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void art(String base64, String id) {
        try {
            NativeImage full = Browser.decode(Base64.getDecoder().decode(base64));
            NativeImage small = new NativeImage(96, 96, false);
            int side = Math.min(full.getWidth(), full.getHeight()); // video covers are wide: take the middle
            full.resizeSubRectTo((full.getWidth() - side) / 2, (full.getHeight() - side) / 2, side, side, small);
            full.close();
            String[] parts = id.split("\t", -1);
            MinecraftClient.getInstance().execute(() -> {
                MinecraftClient.getInstance().getTextureManager().registerTexture(ART,
                        new NativeImageBackedTexture(() -> "aero music art", small) {
                            {
                                sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                                        .get(com.mojang.blaze3d.textures.FilterMode.LINEAR);
                            }
                        });
                artId = parts[0].trim() + "\t" + parts[1].trim();
            });
        } catch (Throwable ignored) { // no cover then
        }
    }
}
