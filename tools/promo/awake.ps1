Add-Type -Name P -Namespace W -MemberDefinition '[DllImport("kernel32.dll")] public static extern uint SetThreadExecutionState(uint f);'
while ($true) {
    [void][W.P]::SetThreadExecutionState([uint32]2147483651)
    Start-Sleep 30
}
