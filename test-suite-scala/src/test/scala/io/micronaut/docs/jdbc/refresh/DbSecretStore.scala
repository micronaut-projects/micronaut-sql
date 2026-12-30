package io.micronaut.docs.jdbc.refresh

import jakarta.inject.Singleton

/** Stands in for an external secret service (Vault, a cloud secret manager, ...) in the documentation example. */
@Singleton
class DbSecretStore:

  @volatile private var password: Option[String] = None

  def currentPassword: Option[String] = password

  def rotate(newPassword: String): Unit = password = Some(newPassword)
