
package entities;

import java.util.Objects;

public class SalesAssociate {

    private final String associateId;
    private final String name;

    public SalesAssociate(String associateId, String name) {
        this.associateId = Objects.requireNonNull(associateId);
        this.name = Objects.requireNonNull(name);
    }

    public String getAssociateId() {
        return associateId;
    }

    public String getName() {
        return name;
    }
}
