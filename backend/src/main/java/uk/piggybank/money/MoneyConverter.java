package uk.piggybank.money;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Tells JPA how to store Money: as a bigint column of pence.
 *
 * autoApply = true means every Money field in every entity uses this converter, so no entity
 * has to ask for it.
 */
@Converter(autoApply = true)
public class MoneyConverter implements AttributeConverter<Money, Long> {

    @Override
    public Long convertToDatabaseColumn(Money money) {
        return money == null ? null : money.pence();
    }

    @Override
    public Money convertToEntityAttribute(Long pence) {
        return pence == null ? null : Money.ofPence(pence);
    }
}
