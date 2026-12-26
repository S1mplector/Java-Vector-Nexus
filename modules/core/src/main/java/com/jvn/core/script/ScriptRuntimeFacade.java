package com.jvn.core.script;

/** Runs scripts by id, whatever language they are written in. */
public interface ScriptRuntimeFacade {
  /** Runs the script with this id. */
  void execute(String scriptId);
}
