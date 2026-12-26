package org.janus.shared.domain.command;

import java.util.List;

/**
 * The commands that a module takes.
 */
public interface Commands {

    List<CommandHandler<?>> handlers();
}
