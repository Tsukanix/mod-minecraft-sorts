# Musique de la Lune volée : découpe « L'Astre de Givre » (piste de Tsukanix, générée par IA) en deux pistes OGG.
#   montée : 0 à 25,6 s (fondu de sortie 0,3 s) -> sounds/music/stolen_moon_rise.ogg (pendant qu'on arrache la lune et qu'elle vole)
#   chute  : 25,65 s à la fin (36 s)            -> sounds/music/stolen_moon_fall.ogg (à l'impact)
# La piste a un court creux à 25,6 s puis l'entrée du final à 25,7 s (plateau fort jusqu'à 32 s, extinction vers 35,5 s) :
# cette entrée ouvre la piste de chute, elle tombe donc pile sur l'impact. Pour une nouvelle chanson, revoir ces bornes.
# Volume ×0,8, stéréo 44,1 kHz (une piste stéréo n'est pas placée dans l'espace par le jeu : elle s'entend partout).
# Il faut VLC (décodage du MP3 et encodage Vorbis).
param(
	[Parameter(Mandatory = $true)][string]$Mp3,
	[string]$Vlc = 'C:\Program Files\VideoLAN\VLC\vlc.exe'
)
$ErrorActionPreference = 'Stop'
$work = Join-Path ([IO.Path]::GetTempPath()) 'arcanum-musique-lune'
New-Item -ItemType Directory -Force $work | Out-Null
$assets = (Resolve-Path (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum')).Path
New-Item -ItemType Directory -Force "$assets\sounds\music" | Out-Null

function Invoke-Vlc([string]$in, [string]$chain, [string]$out) {
	Remove-Item $out -ErrorAction SilentlyContinue
	$p = Start-Process $Vlc -ArgumentList @('-I', 'dummy', '--no-repeat', '--no-loop', "`"$in`"", '--sout', "`"#${chain}:std{access=file,mux=$([IO.Path]::GetExtension($out).TrimStart('.')),dst=$out}`"", 'vlc://quit') -PassThru -WindowStyle Hidden
	if (-not $p.WaitForExit(120000)) { $p.Kill(); throw "VLC bloqué sur $in" }
	if (-not (Test-Path $out)) { throw "VLC n'a rien écrit : $out" }
}

Add-Type -TypeDefinition @"
using System; using System.IO;
public static class MusicCut {
  public static void Run(string src, string dst, double from, double to, double gain, double fadeIn, double fadeOut) {
    byte[] b = File.ReadAllBytes(src);
    int pos = 12, ch = 2, rate = 44100, dataOff = -1, dataLen = 0;
    while (pos + 8 <= b.Length) {
      string id = System.Text.Encoding.ASCII.GetString(b, pos, 4); int len = BitConverter.ToInt32(b, pos + 4);
      if (id == "fmt ") { ch = BitConverter.ToInt16(b, pos + 10); rate = BitConverter.ToInt32(b, pos + 12); }
      if (id == "data") { dataOff = pos + 8; dataLen = Math.Min(len, b.Length - dataOff); break; }
      pos += 8 + len + (len & 1);
    }
    int frames = dataLen / (ch * 2), f0 = (int)(from * rate), f1 = Math.Min(frames, (int)(to * rate)), n = f1 - f0;
    var o = new byte[44 + n * ch * 2];
    Action<int, string> tag = (at, s) => { for (int i = 0; i < 4; i++) o[at + i] = (byte)s[i]; };
    tag(0, "RIFF"); BitConverter.GetBytes(36 + n * ch * 2).CopyTo(o, 4); tag(8, "WAVE"); tag(12, "fmt ");
    BitConverter.GetBytes(16).CopyTo(o, 16); BitConverter.GetBytes((short)1).CopyTo(o, 20); BitConverter.GetBytes((short)ch).CopyTo(o, 22);
    BitConverter.GetBytes(rate).CopyTo(o, 24); BitConverter.GetBytes(rate * ch * 2).CopyTo(o, 28); BitConverter.GetBytes((short)(ch * 2)).CopyTo(o, 32);
    BitConverter.GetBytes((short)16).CopyTo(o, 34); tag(36, "data"); BitConverter.GetBytes(n * ch * 2).CopyTo(o, 40);
    for (int i = 0; i < n; i++) {
      double t = i / (double)rate, left = (n - i) / (double)rate, k = gain;
      if (fadeIn > 0 && t < fadeIn) k *= t / fadeIn;
      if (fadeOut > 0 && left < fadeOut) k *= left / fadeOut;
      for (int c = 0; c < ch; c++) {
        double v = BitConverter.ToInt16(b, dataOff + ((f0 + i) * ch + c) * 2) * k;
        BitConverter.GetBytes((short)Math.Round(Math.Max(-32768, Math.Min(32767, v)))).CopyTo(o, 44 + (i * ch + c) * 2);
      }
    }
    File.WriteAllBytes(dst, o);
  }
}
"@

Invoke-Vlc $Mp3 'transcode{acodec=s16l,channels=2,samplerate=44100}' "$work\piste.wav"
[MusicCut]::Run("$work\piste.wav", "$work\rise.wav", 0.0, 25.6, 0.8, 0.0, 0.3)
[MusicCut]::Run("$work\piste.wav", "$work\fall.wav", 25.65, 36.0, 0.8, 0.01, 0.5)
Invoke-Vlc "$work\rise.wav" 'transcode{acodec=vorb,ab=128,channels=2,samplerate=44100}' "$work\rise.ogg"
Invoke-Vlc "$work\fall.wav" 'transcode{acodec=vorb,ab=128,channels=2,samplerate=44100}' "$work\fall.ogg"
Copy-Item "$work\rise.ogg" "$assets\sounds\music\stolen_moon_rise.ogg" -Force
Copy-Item "$work\fall.ogg" "$assets\sounds\music\stolen_moon_fall.ogg" -Force
"ok : $assets\sounds\music"
