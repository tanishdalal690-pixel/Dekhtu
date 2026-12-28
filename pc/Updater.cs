using System;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using System.Threading.Tasks;
using System.Diagnostics;
using System.Windows.Forms;

namespace Dekhopur;
internal sealed class Updater {
    internal static readonly Version Current = typeof(Updater).Assembly.GetName().Version!;
    const string Repo = "tanishdalal690-pixel/Dekhtu";
    const string Asset = "Dekhopur-Setup.exe";
    static readonly HttpClient Http = new() { Timeout=TimeSpan.FromMinutes(4) };
    bool busy;
    string? offered;
    static Updater(){Http.DefaultRequestHeaders.UserAgent.ParseAdd("Dekhopur-Windows/1.1");Http.DefaultRequestHeaders.Accept.ParseAdd("application/vnd.github+json");}
    internal static bool VersionTag(string? tag, out Version version){
        version=new Version(0,0);return tag!=null && tag.StartsWith("windows-v",StringComparison.Ordinal) && Version.TryParse(tag[9..],out var v) && (version=v) != null;
    }
    internal async Task Check(Form owner,bool manual=false){
      if(busy)return;busy=true;
      try {
        using var response=await Http.GetAsync($"https://api.github.com/repos/{Repo}/releases?per_page=100");
        response.EnsureSuccessStatusCode();
        using var data=JsonDocument.Parse(await response.Content.ReadAsStringAsync());
        Version best=Current;string? tag=null, url=null, digest=null;long size=0;
        foreach(var release in data.RootElement.EnumerateArray()){
          if(release.GetProperty("draft").GetBoolean()||release.GetProperty("prerelease").GetBoolean())continue;
          var candidate=release.GetProperty("tag_name").GetString();
          if(!VersionTag(candidate,out var version)||version<=best)continue;
          foreach(var file in release.GetProperty("assets").EnumerateArray()){
            if(file.GetProperty("name").GetString()!=Asset)continue;
            var expected=$"https://github.com/{Repo}/releases/download/{candidate}/{Asset}";
            var link=file.GetProperty("browser_download_url").GetString();
            if(link!=expected||!file.TryGetProperty("digest",out var d))continue;
            var hash=d.GetString();if(hash==null||hash.Length!=71||!hash.StartsWith("sha256:")||!hash[7..].All(Uri.IsHexDigit))continue;
            var length=file.GetProperty("size").GetInt64();if(length<1024||length>250_000_000)continue;
            best=version;tag=candidate;url=link;digest=hash[7..];size=length;break;
          }
        }
        if(tag==null){if(manual)MessageBox.Show(owner,"You have the latest Windows release.","Dekhopur updates");return;}
        if(!manual&&offered==tag)return;offered=tag;
        if(MessageBox.Show(owner,$"Dekhopur {best} is available. Download the verified installer?", "Dekhopur update",MessageBoxButtons.YesNo,MessageBoxIcon.Information)!=DialogResult.Yes)return;
        var folder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Dekhopur","Updates");Directory.CreateDirectory(folder);
        var temporary=Path.Combine(folder,Guid.NewGuid()+".download");
        try{
          using var download=await Http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead);download.EnsureSuccessStatusCode();
          await using(var source=await download.Content.ReadAsStreamAsync())await using(var target=new FileStream(temporary,FileMode.CreateNew,FileAccess.Write,FileShare.None)){
            var buffer=new byte[65536];long total=0;int read;
            while((read=await source.ReadAsync(buffer))>0){total+=read;if(total>size)throw new IOException("Invalid update size");await target.WriteAsync(buffer.AsMemory(0,read));}
            if(total!=size)throw new IOException("Incomplete update");
          }
          using(var stream=File.OpenRead(temporary))if(!Convert.ToHexString(await SHA256.HashDataAsync(stream)).Equals(digest,StringComparison.OrdinalIgnoreCase))throw new IOException("Update checksum did not match");
          var installer=Path.Combine(folder,"Dekhopur-"+tag+".exe");File.Move(temporary,installer,true);
          if(MessageBox.Show(owner,"Download verified. Close Dekhopur and open the installer now?","Dekhopur update",MessageBoxButtons.YesNo,MessageBoxIcon.Information)==DialogResult.Yes){Process.Start(new ProcessStartInfo(installer){UseShellExecute=true});owner.Close();}
        }finally{if(File.Exists(temporary))File.Delete(temporary);}
      }catch(Exception ex){if(manual||offered!=null)MessageBox.Show(owner,"Could not complete the update. "+ex.Message,"Dekhopur updates");}
      finally{busy=false;}
    }
}
