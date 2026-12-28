using System;
using System.IO;
using System.Drawing;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace Dekhopur;
sealed class Desktop : Form {
    const string Home="https://dekhopur.fun/";
    readonly WebView2 view=new WebView2 { Dock=DockStyle.Fill, DefaultBackgroundColor=Color.FromArgb(10,10,13) };
    readonly Panel bar=new Panel {Dock=DockStyle.Top,Height=46,BackColor=Color.FromArgb(16,16,20)};
    bool couch, full;
    FormWindowState saved;
    CoreWebView2 Web=>view.CoreWebView2;
    static bool Trusted(string url)=>Uri.TryCreate(url,UriKind.Absolute,out var u) && u.Scheme=="https" && u.IsDefaultPort &&
        (u.Host=="dekhopur.fun"||u.Host=="www.dekhopur.fun"||u.Host=="dekhopur.com"||u.Host=="www.dekhopur.com");
    static string Read(string file){
        using var reader=new StreamReader(typeof(Desktop).Assembly.GetManifestResourceStream("Dekhopur."+file));
        return reader.ReadToEnd();
    }
    void Toggle(){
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
        var b=new Button{Text=caption,Dock=DockStyle.Left,Width=width,FlatStyle=FlatStyle.Flat,ForeColor=Color.White,Font=new Font("Segoe UI",10),Cursor=Cursors.Hand};
        b.FlatAppearance.BorderSize=0;
        b.FlatAppearance.MouseOverBackColor=Color.FromArgb(52,36,44);
        b.Click+=(_,_)=>{click();view.Focus();};
        bar.Controls.Add(b);
        return b;
    }
    Desktop(bool test){
        Text="Dekhopur";BackColor=Color.Black;Size=new Size(1360,820);MinimumSize=new Size(860,540);
        StartPosition=FormStartPosition.CenterScreen;
        Controls.Add(view);Controls.Add(bar);
        Add("Fullscreen   F11",135,Toggle);
        Add("Couch mode   F8",150,Mode);
        Add("Reload",82,()=>Web?.Reload());
        Add("Forward",88,()=>{if(view.CanGoForward)view.GoForward();});
        Add("Back",65,()=>{if(view.CanGoBack)view.GoBack();});
        var logo=Add("DEKHOPUR",145,()=>Web?.Navigate(Home));
        logo.ForeColor=Color.FromArgb(255,44,65);logo.Font=new Font("Segoe UI",14,FontStyle.Bold);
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
            Web.ContainsFullScreenElementChanged+=(_,_)=>{if(Web.ContainsFullScreenElement && !full)Toggle();};
            Web.WebMessageReceived+=(_,e)=>{
                if(!Trusted(e.Source))return;
                string command; try{command=e.TryGetWebMessageAsString();}catch{return;}
                if(command=="fullscreen")Toggle();
                else if(command=="couch")Mode();
                else if(command=="back" && view.CanGoBack)view.GoBack();
            };
            Web.NavigationCompleted+=async (_,e)=>{
                if(test){
                    await Web.ExecuteScriptAsync(motion);
                    var result=await Web.ExecuteScriptAsync("!!document.getElementById('dp-pc') && !!document.querySelector('#dp-pc-rail')");
                    if(result!="true"||Trusted("https://dekhopur.fun.example.org/")||!Trusted(Home))Environment.Exit(1);
                    Environment.Exit(0);
                }
                if(!e.IsSuccess||!Trusted(Web.Source))return;
                if(couch)await Web.ExecuteScriptAsync(tv);
                if(Trusted(Web.Source))await Web.ExecuteScriptAsync(couch?"window.__dpCouch=true;"+motion:motion);
            };
            if(test)Web.NavigateToString("<main><div id='hero'></div><a class='streamcard'>Demo</a></main>");
            else {foreach(var c in await Web.CookieManager.GetCookiesAsync(Home)) if(c.Name=="dp_tv_layout") Web.CookieManager.DeleteCookie(c); Web.Navigate(Home);}
          } catch(Exception ex){
            if(test){File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"test.log"),ex.ToString());Environment.Exit(2);}
            MessageBox.Show("Dekhopur could not start. Check that Microsoft Edge WebView2 Runtime is installed.\n"+ex.Message);Close();
          }
        };
    }
    [STAThread] static void Main(string[] args){ApplicationConfiguration.Initialize();Application.Run(new Desktop(Array.IndexOf(args,"--self-test")>=0));}
}
