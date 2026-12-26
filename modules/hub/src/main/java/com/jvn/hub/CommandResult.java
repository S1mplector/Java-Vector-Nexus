package com.jvn.hub;

/** What a finished command returned. The exit code is -1 if it didn't start or timed out. */
record CommandResult(int exitCode, String output) {}
