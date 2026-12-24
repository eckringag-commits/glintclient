# Tells Glint Client which song is playing, through the media controls that are built into Windows.
# Writes one JSON line per update. Reads NEXT, PREV and PLAYPAUSE. Stops when the game closes its input.
param([string]$Source = 'spotify')
$ErrorActionPreference = 'Stop'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$out = New-Object System.IO.StreamWriter([Console]::OpenStandardOutput(), $utf8)
$out.AutoFlush = $true
$in = New-Object System.IO.StreamReader([Console]::OpenStandardInput(), $utf8)

function Send($data) { $out.WriteLine((ConvertTo-Json $data -Compress)) }

try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    $asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
        $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetGenericArguments().Count -eq 1 -and
        $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
    } | Select-Object -First 1
    function Wait-For($operation, [Type]$type) {
        $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
        if (-not $task.Wait(4000)) { throw 'timeout' }
        $task.Result
    }
    $managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
    $propertiesType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
    $streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
    # PowerShell does not see the members of a stream by itself, so they are called through this type.
    $rawStreamType = [Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $readerType = [Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $manager = Wait-For ($managerType::RequestAsync()) $managerType
} catch {
    Send @{ error = "Windows media controls are not available: $($_.Exception.Message)" }
    exit 1
}

$lastSong = ''
$artTries = 0
$line = $in.ReadLineAsync()
while ($true) {
    $session = $null
    foreach ($s in $manager.GetSessions()) {
        if ($Source -eq 'any' -or $s.SourceAppUserModelId -like '*spotify*') { $session = $s; break }
    }
    # Without the Spotify app: whatever plays, such as Spotify in a browser.
    if ($null -eq $session -and $Source -eq 'auto') { $session = $manager.GetCurrentSession() }
    while ($line.IsCompleted) {
        $command = $line.Result
        if ($null -eq $command) { exit 0 }
        if ($null -ne $session) {
            try {
                switch ($command) {
                    'NEXT' { $null = Wait-For ($session.TrySkipNextAsync()) ([bool]) }
                    'PREV' { $null = Wait-For ($session.TrySkipPreviousAsync()) ([bool]) }
                    'PLAYPAUSE' { $null = Wait-For ($session.TryTogglePlayPauseAsync()) ([bool]) }
                }
            } catch { }
        }
        $line = $in.ReadLineAsync()
    }
    if ($null -eq $session) {
        $lastSong = ''
        Send @{ none = $true }
    } else {
        try {
            $p = Wait-For ($session.TryGetMediaPropertiesAsync()) $propertiesType
            $playing = "$($session.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing'
            $t = $session.GetTimelineProperties()
            $position = $t.Position.TotalSeconds
            if ($playing -and $t.LastUpdatedTime.Year -gt 2000) {
                $position += ([DateTimeOffset]::UtcNow - $t.LastUpdatedTime).TotalSeconds
            }
            $data = @{ title = "$($p.Title)"; artist = "$($p.Artist)"; playing = $playing
                position = $position; duration = $t.EndTime.TotalSeconds }
            $song = "$($p.Title)|$($p.Artist)"
            if ($song -ne $lastSong) {
                $lastSong = $song
                $artTries = 25
                $data.art = ''
            }
            # The cover sometimes arrives a little later than the title.
            if ($artTries -gt 0) {
                $artTries--
                try {
                    if ($null -eq $p.Thumbnail) {
                        if ($artTries -eq 0) { $data.artError = "this song has none" }
                    } else {
                        $stream = Wait-For ($p.Thumbnail.OpenReadAsync()) $streamType
                        $size = [uint32]$rawStreamType.GetProperty('Size').GetValue($stream)
                        if ($size -eq 0 -or $size -ge 5000000) { $data.artError = "strange size $size" } else {
                            $reader = New-Object Windows.Storage.Streams.DataReader($rawStreamType.GetMethod('GetInputStreamAt').Invoke($stream, @([uint64]0)))
                            $null = Wait-For ($reader.LoadAsync($size)) ([uint32])
                            $bytes = New-Object byte[] $size
                            $reader.ReadBytes($bytes)
                            $data.art = [Convert]::ToBase64String($bytes)
                            $artTries = 0
                        }
                    }
                } catch { $data.artError = "$($_.Exception.Message)" }
            }
            Send $data
        } catch { }
    }
    Start-Sleep -Milliseconds 400
}
