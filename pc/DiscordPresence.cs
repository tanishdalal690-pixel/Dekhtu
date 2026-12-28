using System;
using System.IO;
using System.IO.Pipes;
using System.Buffers.Binary;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;

namespace Dekhopur;
internal sealed class DiscordPresence : IDisposable {
    CancellationTokenSource? cancellation;
    internal static bool ValidId(string? s)=>s!=null&&s.Length>=16&&s.Length<=22&&ulong.TryParse(s,out _);
    internal void Start(string id){Stop();if(!ValidId(id))return;cancellation=new CancellationTokenSource();_=Run(id,cancellation.Token);}
    internal void Stop(){cancellation?.Cancel();cancellation?.Dispose();cancellation=null;}
    public void Dispose()=>Stop();
    static async Task Send(NamedPipeClientStream pipe,int op,object payload,CancellationToken ct){
        var bytes=JsonSerializer.SerializeToUtf8Bytes(payload);var header=new byte[8];BinaryPrimitives.WriteInt32LittleEndian(header,op);BinaryPrimitives.WriteInt32LittleEndian(header.AsSpan(4),bytes.Length);await pipe.WriteAsync(header,ct);await pipe.WriteAsync(bytes,ct);await pipe.FlushAsync(ct);
    }
    static async Task<JsonDocument> Read(NamedPipeClientStream pipe,CancellationToken ct){
        var header=new byte[8];await pipe.ReadExactlyAsync(header,ct);int len=BinaryPrimitives.ReadInt32LittleEndian(header.AsSpan(4));if(len<1||len>1_000_000)throw new IOException("Invalid Discord packet");var body=new byte[len];await pipe.ReadExactlyAsync(body,ct);return JsonDocument.Parse(body);
    }
    static async Task Run(string id,CancellationToken ct){
      while(!ct.IsCancellationRequested){
        try{
          for(int i=0;i<10&&!ct.IsCancellationRequested;i++){
            using var pipe=new NamedPipeClientStream(".","discord-ipc-"+i,PipeDirection.InOut,PipeOptions.Asynchronous);
            try{await pipe.ConnectAsync(300,ct);}catch(TimeoutException){continue;}
            using var handshake=CancellationTokenSource.CreateLinkedTokenSource(ct);handshake.CancelAfter(5000);
            await Send(pipe,0,new {v=1,client_id=id},handshake.Token);using var ready=await Read(pipe,handshake.Token);
            if(!ready.RootElement.TryGetProperty("evt",out var ev)||ev.GetString()!="READY")continue;
            await Send(pipe,1,new {cmd="SET_ACTIVITY",args=new {pid=Environment.ProcessId,activity=new {details="Using Dekhopur",state="Windows app"}},nonce=Guid.NewGuid().ToString()},handshake.Token);
            using var reply=await Read(pipe,handshake.Token);
            try{while(!ct.IsCancellationRequested){using var packet=await Read(pipe,ct);}}catch(IOException){}finally{if(pipe.IsConnected){try{using var timeout=new CancellationTokenSource(500);await Send(pipe,1,new {cmd="SET_ACTIVITY",args=new {pid=Environment.ProcessId,activity=(object?)null},nonce=Guid.NewGuid().ToString()},timeout.Token);}catch{}}}
            break;
          }
        }catch(OperationCanceledException){if(ct.IsCancellationRequested)return;}catch(IOException){}catch(UnauthorizedAccessException){}catch(JsonException){}
        try{await Task.Delay(15000,ct);}catch(OperationCanceledException){return;}
      }
    }
}
