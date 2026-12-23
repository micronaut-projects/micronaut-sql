import { OneObject } from "java:io.micronaut.context.typescript";
import { Singleton } from "java:jakarta.inject";

/** Stands in for an external secret service (Vault, a cloud secret manager, ...) in the documentation example. */
@OneObject
@Singleton
export class DbSecretStore {
    private password: string | null = null;

    currentPassword(): string | null {
        return this.password;
    }

    rotate(newPassword: string): void {
        this.password = newPassword;
    }
}
