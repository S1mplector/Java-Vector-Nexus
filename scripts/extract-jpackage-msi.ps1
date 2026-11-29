# JDK 21 embeds the MSI as the named RCDATA resource "msi" in its EXE wrapper.
param([Parameter(Mandatory)][string]$Installer, [Parameter(Mandatory)][string]$Destination)
$ErrorActionPreference = 'Stop'
Add-Type -TypeDefinition @'
using System;
using System.ComponentModel;
using System.IO;
using System.Runtime.InteropServices;

public static class JpackageMsi {
    [DllImport("kernel32", CharSet=CharSet.Unicode, SetLastError=true)]
    static extern IntPtr LoadLibraryEx(string path, IntPtr file, uint flags);
    [DllImport("kernel32", CharSet=CharSet.Unicode, SetLastError=true)]
    static extern IntPtr FindResource(IntPtr module, string name, IntPtr type);
    [DllImport("kernel32", SetLastError=true)]
    static extern uint SizeofResource(IntPtr module, IntPtr resource);
    [DllImport("kernel32", SetLastError=true)]
    static extern IntPtr LoadResource(IntPtr module, IntPtr resource);
    [DllImport("kernel32")]
    static extern IntPtr LockResource(IntPtr resource);
    [DllImport("kernel32")]
    static extern bool FreeLibrary(IntPtr module);

    public static void Extract(string source, string output) {
        IntPtr module = LoadLibraryEx(source, IntPtr.Zero, 2); // LOAD_LIBRARY_AS_DATAFILE
        if (module == IntPtr.Zero) throw new Win32Exception();
        try {
            IntPtr resource = FindResource(module, "msi", (IntPtr)10);
            if (resource == IntPtr.Zero) throw new Win32Exception();
            int size = checked((int)SizeofResource(module, resource));
            IntPtr data = LockResource(LoadResource(module, resource));
            if (size == 0 || data == IntPtr.Zero) throw new InvalidDataException("Empty MSI resource");
            byte[] buffer = new byte[Math.Min(65536, size)];
            using (Stream file = File.Create(output)) {
                for (int offset = 0; offset < size;) {
                    int count = Math.Min(buffer.Length, size - offset);
                    Marshal.Copy(IntPtr.Add(data, offset), buffer, 0, count);
                    file.Write(buffer, 0, count);
                    offset += count;
                }
            }
        } finally { FreeLibrary(module); }
    }
}
'@
[JpackageMsi]::Extract($Installer, $Destination)
