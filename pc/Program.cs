using System;
using System.IO;
using System.Drawing;
using System.Windows.Forms;
using System.Threading.Tasks;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace Dekhopur;
sealed class Desktop : Form {
    const string Home="https://dekhopur.fun/";
    readonly WebView2 view=new WebView2 { Dock=DockStyle.Fill, DefaultBackgroundColor=Color.FromArgb(10,10,13) };
    readonly Panel bar=new Panel {Dock=DockStyle.Top,Height=55,BackColor=Color.FromArgb(15,15,21)};
    bool couch, full, mini, videoFullscreen;
    Rectangle previousBounds;
    Size previousMinimum;
    FormWindowState previousWindowState;
    readonly Updater updater=new();
    readonly DiscordPresence discord=new();
    readonly System.Windows.Forms.Timer updateTimer=new(){Interval=6*60*60*1000};
    static string SettingsFolder=>Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Dekhopur");
    static string DiscordFile=>Path.Combine(SettingsFolder,"discord-id.txt");
    void Mini(){
        if(full)Toggle();
        if(!mini){
            previousBounds=Bounds;previousWindowState=WindowState;previousMinimum=MinimumSize;
            WindowState=FormWindowState.Normal;MinimumSize=new Size(340,230);
            var area=Screen.FromControl(this).WorkingArea;
            Size=new Size(520,340);Location=new Point(area.Right-Width-16,area.Bottom-Height-16);
            TopMost=true;bar.Visible=false;Text="Dekhopur • Mini window (F9 to restore)";
        }else{
            TopMost=false;MinimumSize=previousMinimum;Bounds=previousBounds;WindowState=previousWindowState;
            bar.Visible=true;Text="Dekhopur";
        }
        mini=!mini;view.Focus();
    }
    void DiscordSettings(){
        using var dialog=new Form{Text="Discord Rich Presence",Size=new Size(470,225),StartPosition=FormStartPosition.CenterParent,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false};
        var label=new Label{Text="Optional: enter your Discord application ID to share only ‘Using Dekhopur’. No title, playback history, or login information is shared.",Left=15,Top=15,Width=420,Height=54};
        var id=new TextBox{Left=15,Top=75,Width=420,PlaceholderText="Discord application ID"};
        try{if(File.Exists(DiscordFile))id.Text=File.ReadAllText(DiscordFile);}catch{}
        var save=new Button{Text="Enable",Left=15,Top=115,Width=110};
        var disable=new Button{Text="Disable",Left=135,Top=115,Width=110};
        save.Click+=(_,_)=>{var value=id.Text.Trim();if(!DiscordPresence.ValidId(value)){MessageBox.Show(dialog,"Enter a valid numeric application ID.");return;}try{Directory.CreateDirectory(SettingsFolder);File.WriteAllText(DiscordFile,value);discord.Start(value);dialog.Close();}catch(IOException ex){MessageBox.Show(dialog,ex.Message);}};
        disable.Click+=(_,_)=>{try{if(File.Exists(DiscordFile))File.Delete(DiscordFile);discord.Stop();dialog.Close();}catch(IOException ex){MessageBox.Show(dialog,ex.Message);}};
        dialog.Controls.AddRange(new Control[]{label,id,save,disable});dialog.ShowDialog(this);
    }
    FormWindowState saved;
    CoreWebView2 Web=>view.CoreWebView2;
    static bool Trusted(string url)=>Uri.TryCreate(url,UriKind.Absolute,out var u) && u.Scheme=="https" && u.IsDefaultPort &&
        (u.Host=="dekhopur.fun"||u.Host=="www.dekhopur.fun"||u.Host=="dekhopur.com"||u.Host=="www.dekhopur.com");
    static string Read(string file){
        using var reader=new StreamReader(typeof(Desktop).Assembly.GetManifestResourceStream("Dekhopur."+file)??throw new FileNotFoundException(file));
        return reader.ReadToEnd();
    }
    void Toggle(){
        if(mini)Mini();
        if(!full) saved=WindowState;
        full=!full;
        WindowState=FormWindowState.Normal;
        FormBorderStyle=full?FormBorderStyle.None:FormBorderStyle.Sizable;
        bar.Visible=!full;
        WindowState=full?FormWindowState.Maximized:saved;
        view.Focus();
    }
    async void Mode(){
        if(Web==null)return;
        couch=!couch;
        if(!couch){
            var manager=Web.CookieManager;
            foreach(var cookie in await manager.GetCookiesAsync(Home))
                if(cookie.Name=="dp_tv_layout") manager.DeleteCookie(cookie);
        }
        Web.Navigate(couch?Home+"?tv=1":Home);
        view.Focus();
    }
    Button Add(string caption,int width,Action click){
        var b=new Button{Text=caption,Dock=DockStyle.Left,Width=width,FlatStyle=FlatStyle.Flat,ForeColor=Color.FromArgb(225,225,233),Font=new Font("Segoe UI Semibold",9.5f),Cursor=Cursors.Hand,BackColor=Color.FromArgb(15,15,21)};
        b.FlatAppearance.BorderSize=0;
        b.FlatAppearance.MouseOverBackColor=Color.FromArgb(35,35,46);b.FlatAppearance.MouseDownBackColor=Color.FromArgb(68,23,38);
        b.Click+=(_,_)=>{click();view.Focus();};
        bar.Controls.Add(b);
        return b;
    }
    Desktop(bool test){
        Text="Dekhopur";BackColor=Color.FromArgb(10,10,14);Size=new Size(1440,900);MinimumSize=new Size(860,540);
        StartPosition=FormStartPosition.CenterScreen;
        KeyPreview=true;
        KeyDown+=(_,e)=>{if(e.KeyCode==Keys.F9){e.Handled=true;Mini();}else if(e.KeyCode==Keys.F11){e.Handled=true;Toggle();}else if(e.KeyCode==Keys.F8){e.Handled=true;Mode();}};
        FormClosed+=(_,_)=>{updateTimer.Stop();discord.Dispose();};
        updateTimer.Tick+=async (_,_)=>await updater.Check(this);
        Controls.Add(view);Controls.Add(bar);
        Add("Settings",90,()=>{var menu=new ContextMenuStrip();menu.Items.Add("Check for updates",null,async (_,_)=>await updater.Check(this,true));if(!couch && Web!=null && Trusted(Web.Source)){
            menu.Items.Add("Toggle UI FPS counter",null,async (_,_)=>{
                if(Trusted(Web.Source))await Web.ExecuteScriptAsync("window.dpGraphics?.('meter')");
            });
            menu.Items.Add("Switch effects (Auto / Light)",null,async (_,_)=>{
                if(!Trusted(Web.Source))return;
                var graphics=await Web.ExecuteScriptAsync("window.dpGraphics?.('effects')");
                if(graphics!="null")MessageBox.Show(this,graphics.Contains("light")?"Light effects enabled.":"Adaptive effects enabled. Target: 120 FPS on supported displays.","Dekhopur graphics");
            });
        }
        menu.Items.Add("Discord presence",null,(_,_)=>DiscordSettings());menu.Items.Add("Mini window   F9",null,(_,_)=>Mini());menu.Closed+=(_,_)=>menu.Dispose();menu.Show(bar,new Point(Math.Max(0,bar.Width-220),bar.Height));});
        Add("Mini   F9",82,Mini);
        Add("Fullscreen  F11",126,Toggle);
        Add("Couch  F8",105,Mode);
        Add("Reload",75,()=>Web?.Reload());
        Add("Forward",75,()=>{if(view.CanGoForward)view.GoForward();});
        Add("Back",65,()=>{if(view.CanGoBack)view.GoBack();});
        var logo=Add("▸  DEKHOPUR",164,()=>Web?.Navigate(Home));
        logo.ForeColor=Color.FromArgb(255,73,99);logo.Font=new Font("Segoe UI",13,FontStyle.Bold);logo.FlatAppearance.MouseOverBackColor=Color.FromArgb(56,19,33);
        Shown+=async (_,_)=>{
          try {
            var path=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Dekhopur","Browser");
            var env=await CoreWebView2Environment.CreateAsync(null,path);
            await view.EnsureCoreWebView2Async(env);
            var motion=Read("motion.js");
            var tv=Read("tv-remote.js")+"\n"+Read("tv-cinema.js");
            Web.Settings.AreHostObjectsAllowed=false;
            Web.Settings.IsWebMessageEnabled=true;
            Web.NavigationStarting+=(_,e)=>{if(!test&&!Trusted(e.Uri))e.Cancel=true;};
            Web.NewWindowRequested+=(_,e)=>{e.Handled=true;if(Trusted(e.Uri))Web.Navigate(e.Uri);};
            Web.ContainsFullScreenElementChanged+=(_,_)=>{if(Web.ContainsFullScreenElement && !full){Toggle();videoFullscreen=true;}else if(!Web.ContainsFullScreenElement && videoFullscreen){videoFullscreen=false;if(full)Toggle();}};
            Web.WebMessageReceived+=(_,e)=>{
                if(!Trusted(e.Source))return;
                string command; try{command=e.TryGetWebMessageAsString();}catch{return;}
                if(command is "edition:ishq" or "edition:jang" or "edition:off"){
                    bool war=command=="edition:jang",active=command!="edition:off";
                    bar.BackColor=active?(war?Color.FromArgb(19,34,45):Color.FromArgb(49,14,27)):Color.FromArgb(15,15,21);
                    foreach(Control b in bar.Controls){
                        b.BackColor=bar.BackColor;
                        b.ForeColor=active?Color.FromArgb(255,222,175):b==logo?Color.FromArgb(255,73,99):Color.FromArgb(225,225,233);
                        if(b is Button button)button.FlatAppearance.MouseOverBackColor=active?(war?Color.FromArgb(50,73,84):Color.FromArgb(90,32,48)):Color.FromArgb(35,35,46);
                    }
                    if(!mini)Text=active?"Dekhopur   ·   Love & War   /   "+(war?"Jang":"Ishq"):"Dekhopur";
                }
                else if(command.StartsWith("poster:",StringComparison.Ordinal) && PosterViewer.Actor(command[7..])!=null){
                    var id=command[7..];
                    // Leave the WebView2 callback before starting a modal message loop.
                    BeginInvoke(new Action(()=>{
                        if(IsDisposed || !Trusted(Web.Source) || !Enabled)return;
                        using var viewer=new PosterViewer(this,id);
                        viewer.ShowDialog(this);
                        view.Focus();
                    }));
                }
                else if(command=="fullscreen")Toggle();
                else if(command=="couch")Mode();
                else if(command=="mini")Mini();
                else if(command=="back" && view.CanGoBack)view.GoBack();
            };
            Web.NavigationCompleted+=async (_,e)=>{
                if(test){
                    await Web.ExecuteScriptAsync("window.testCommands=[];document.documentElement.setAttribute('data-dp-love-war','');");
                    await Web.ExecuteScriptAsync(motion.Replace("window.chrome?.webview?.postMessage(s)","window.testCommands.push(s)"));
                    await Web.ExecuteScriptAsync("document.querySelectorAll('.dp-first-look').forEach(b=>b.click());document.querySelector('#dpLwBanner').dataset.side='jang'");
                    var graphicsTest=await Web.ExecuteScriptAsync("(()=>{const g=window.dpGraphics;const layers=document.querySelectorAll('#dpLwBanner .pc-landscape > svg');return layers.length===3 && g('meter')==='auto+fps' && !!document.getElementById('pc-fps') && g('meter')==='auto' && g('effects')==='light' && g('effects')==='auto'})()");
                    if(graphicsTest!="true")Environment.Exit(1);
                    var eventTest=await Web.ExecuteScriptAsync("(()=>{document.querySelector('.pc-replay').click();const d=document.querySelector('#pc-reveal');const ok=d.open && document.documentElement.dataset.pcEdition==='jang' && window.testCommands.join(',')==='edition:ishq,poster:ranbir,poster:alia,poster:vicky,edition:jang';d.close();document.documentElement.removeAttribute('data-dp-love-war');return ok})()");
                    if(eventTest!="true" || PosterViewer.Actor("alia")!="Alia Bhatt" || PosterViewer.Actor("unknown")!=null)Environment.Exit(1);
                    var result=await Web.ExecuteScriptAsync("!document.querySelector('.pc-edition-link') && !!document.getElementById('dp-pc') && !!document.querySelector('#dp-pc-rail') && document.querySelectorAll('#dpLwCast .dp-first-look').length===3 && !document.querySelector('#dpLwCast img') && !!document.querySelector('.pc-replay')");
                    if(result!="true"||!Updater.VersionTag("windows-v99.0.0",out var version)||version<=Updater.Current||Updater.VersionTag("android-v99.0.0",out var nonWindowsVersion)||!DiscordPresence.ValidId("123456789012345678")||DiscordPresence.ValidId("invalid")||Trusted("https://dekhopur.fun.example.org/")||!Trusted(Home))Environment.Exit(1);
                    Environment.Exit(0);
                }
                if(!e.IsSuccess||!Trusted(Web.Source))return;
                if(couch)await Web.ExecuteScriptAsync(tv);
                if(Trusted(Web.Source))await Web.ExecuteScriptAsync(couch?"window.__dpCouch=true;"+motion:motion);
            };
            if(test)Web.NavigateToString("<main><section id='dpLwBanner'><button class='lw-letter'>Open letter</button></section><section id='dpLwCast'><div class='lw-cast-grid'><img></div></section><div id='hero'></div><a class='streamcard'>Demo</a></main>");
            else {foreach(var c in await Web.CookieManager.GetCookiesAsync(Home)) if(c.Name=="dp_tv_layout") Web.CookieManager.DeleteCookie(c); Web.Navigate(Home);
                try{if(File.Exists(DiscordFile))discord.Start(File.ReadAllText(DiscordFile).Trim());}catch(IOException){}
                updateTimer.Start();
                await Task.Delay(4500);if(!IsDisposed)await updater.Check(this);
            }
          } catch(Exception ex){
            if(test){File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"test.log"),ex.ToString());Environment.Exit(2);}
            MessageBox.Show("Dekhopur could not start. Check that Microsoft Edge WebView2 Runtime is installed.\n"+ex.Message);Close();
          }
        };
    }
    [STAThread] static void Main(string[] args){ApplicationConfiguration.Initialize();Application.Run(new Desktop(Array.IndexOf(args,"--self-test")>=0));}
}
