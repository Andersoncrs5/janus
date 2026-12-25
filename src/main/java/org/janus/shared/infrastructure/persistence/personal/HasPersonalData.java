package org.janus.shared.infrastructure.persistence.personal;

/**
 * A repository whose table has something about a user. It says what the user gets in a copy of their data, and what
 * becomes of it when Janus has to forget the user.
 */
public interface HasPersonalData {

    PersonalData personalData();
}
