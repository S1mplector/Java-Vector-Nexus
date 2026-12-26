package com.jvn.core.script;

/** Runs scripts by id, whatever language they are written in. */
public interface ScriptRuntimeFacade {
  void execute(String scriptId);
}
