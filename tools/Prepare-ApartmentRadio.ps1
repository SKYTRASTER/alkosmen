param(
    [Parameter(Mandatory)][string]$Source,
    [double]$StartSeconds = 25.1
)

$ErrorActionPreference = 'Stop'
$sourcePath = (Resolve-Path -LiteralPath $Source).Path
$dir = Join-Path $PSScriptRoot '../src/main/resources/alkosmen/sounds/zuevka'
$offset = $StartSeconds.ToString([Globalization.CultureInfo]::InvariantCulture)
# Both tracks share the same clock. Trim the echo tail to the length of the clean mix.
$filter = '[0:a:0]aresample=44100,aformat=channel_layouts=stereo,afade=t=in:d=0.18,asplit=2[room][copy];' +
    '[copy]pan=mono|c0=0.5*c0+0.5*c1,asplit=2[wall][clock];' +
    '[wall]highpass=f=70,lowpass=f=740,lowpass=f=1550,' +
    'aecho=0.8:0.85:37|74:0.20|0.10[echo];' +
    '[clock]aformat=channel_layouts=mono,volume=0[mute];' +
    '[mute][echo]amix=duration=first:normalize=0[hall]'
ffmpeg -v error -y -ss $offset -i $sourcePath -filter_complex $filter `
    -map '[room]' -map_metadata -1 -c:a libvorbis -q:a 6 "$dir/apartment_1.ogg" `
    -map '[hall]' -map_metadata -1 -c:a libvorbis -q:a 3 "$dir/apartment_1_hall.ogg"
if ($LASTEXITCODE -ne 0) { throw 'FFmpeg failed to prepare apartment audio.' }
