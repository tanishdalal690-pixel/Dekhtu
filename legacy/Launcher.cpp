#define WIN32_LEAN_AND_MEAN
#define UNICODE
#define _UNICODE
#define _WIN32_WINNT 0x0601
#include <windows.h>
#include <shellapi.h>

constexpr int IDD_MAIN=100;
constexpr int IDC_OPEN=101;
constexpr int IDC_MODERN=102;
constexpr wchar_t HOME[]=L"https://dekhopur.fun/";
constexpr wchar_t MODERN[]=L"https://github.com/tanishdalal690-pixel/Dekhtu/releases/tag/windows-v1.1.0";

static void Open(HWND hwnd,const wchar_t* url) {
    const HINSTANCE status=ShellExecuteW(hwnd,L"open",url,nullptr,nullptr,SW_SHOWNORMAL);
    if(reinterpret_cast<INT_PTR>(status)<=32)
        MessageBoxW(hwnd,L"Windows could not open the default browser. The address is dekhopur.fun.\nUse a currently supported operating system and browser.",L"Dekhopur",MB_OK|MB_ICONWARNING);
}
static INT_PTR CALLBACK Dialog(HWND hwnd,UINT message,WPARAM wParam,LPARAM) {
    switch(message) {
      case WM_INITDIALOG: return TRUE;
      case WM_COMMAND:
        switch(LOWORD(wParam)) {
          case IDC_OPEN: Open(hwnd,HOME); return TRUE;
          case IDC_MODERN: Open(hwnd,MODERN); return TRUE;
          case IDCANCEL: EndDialog(hwnd,0); return TRUE;
        }
        break;
      case WM_CLOSE: EndDialog(hwnd,0); return TRUE;
    }
    return FALSE;
}
extern "C" void __cdecl Entry() {
    int argc=0;
    LPWSTR* argv=CommandLineToArgvW(GetCommandLineW(),&argc);
    const bool test=argv && argc==2 && lstrcmpW(argv[1],L"--self-test")==0;
    if(argv) LocalFree(argv);
    HINSTANCE module=GetModuleHandleW(nullptr);
    if(test) {
        const bool resource=FindResourceW(module,MAKEINTRESOURCEW(IDD_MAIN),RT_DIALOG)!=nullptr;
        ExitProcess(resource && lstrcmpW(HOME,L"https://dekhopur.fun/")==0?0:1);
    }
    const INT_PTR result=DialogBoxParamW(module,MAKEINTRESOURCEW(IDD_MAIN),nullptr,Dialog,0);
    ExitProcess(result==-1?1:0);
}
