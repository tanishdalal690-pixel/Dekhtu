using System;
using System.Drawing;
using System.IO;
using System.Net.Http;
using System.Threading;
using System.Windows.Forms;

namespace Dekhopur;
sealed class PosterViewer : Form {
    static readonly HttpClient Images = new(new HttpClientHandler { AllowAutoRedirect=false }) {
        Timeout=TimeSpan.FromSeconds(20), MaxResponseContentBufferSize=16*1024*1024
    };
    internal static string? Actor(string id) => id switch {
        "ranbir"=>"Ranbir Kapoor", "alia"=>"Alia Bhatt", "vicky"=>"Vicky Kaushal", _=>null
    };
    internal PosterViewer(Form owner,string id) {
        string actor=Actor(id) ?? throw new ArgumentException(nameof(id));
        Text=actor+" · Love & War";
        FormBorderStyle=FormBorderStyle.None;
        StartPosition=FormStartPosition.Manual;
        Bounds=Screen.FromControl(owner).Bounds;
        BackColor=Color.FromArgb(13,9,13);
        ForeColor=Color.FromArgb(255,226,174);
        ShowInTaskbar=false;
        KeyPreview=true;
        var image=new PictureBox {Dock=DockStyle.Fill,SizeMode=PictureBoxSizeMode.Zoom,AccessibleName=Text};
        var bar=new Panel {Dock=DockStyle.Top,Height=60,Padding=new Padding(24,6,16,6)};
        var label=new Label {Dock=DockStyle.Fill,TextAlign=ContentAlignment.MiddleLeft,Font=new Font("Georgia",15),Text=actor+"   ·   Loading…"};
        var close=new Button {Dock=DockStyle.Right,Width=132,FlatStyle=FlatStyle.Flat,Text="Close    Esc",AccessibleName="Close poster"};
        close.Click+=(_,_)=>Close();
        KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Escape){e.Handled=true;Close();}};
        bar.Controls.Add(label);bar.Controls.Add(close);
        Controls.Add(image);Controls.Add(bar);
        var cancel=new CancellationTokenSource();
        FormClosed+=(_,_)=>{cancel.Cancel();image.Image?.Dispose();cancel.Dispose();};
        Shown+=async (_,_)=>{
            try {
                var bytes=await Images.GetByteArrayAsync("https://dekhopur.fun/__dp-love-war/posters/v1/"+id+".jpg",cancel.Token);
                if(IsDisposed||cancel.IsCancellationRequested)return;
                using var stream=new MemoryStream(bytes);
                using var source=Image.FromStream(stream);
                image.Image=new Bitmap(source);
                label.Text=Text;
            } catch(Exception) {
                if(!IsDisposed&&!cancel.IsCancellationRequested)label.Text=actor+"   ·   Could not load poster. Close and try again.";
            }
        };
    }
}
