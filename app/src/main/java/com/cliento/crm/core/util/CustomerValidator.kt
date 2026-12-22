package com.cliento.crm.core.util

enum class ValidationError {
    SUBSCRIPTION_REQUIRED,
    PHONE_REQUIRED,
    PHONE_INVALID,
    PHONE_DUPLICATE,
    INVALID_AMOUNT
}

object CustomerValidator {

    fun validate(
        subscriptionName: String,
        phoneNumber: String,
        purchaseAmountRaw: String,
        isDuplicatePhone: Boolean = false
    ): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        if (subscriptionName.trim().isEmpty()) {
            errors.add(ValidationError.SUBSCRIPTION_REQUIRED)
        }
        if (phoneNumber.trim().isEmpty()) {
            errors.add(ValidationError.PHONE_REQUIRED)
        } else if (!PhoneNormalizer.isValid(phoneNumber)) {
            errors.add(ValidationError.PHONE_INVALID)
        } else if (isDuplicatePhone) {
            errors.add(ValidationError.PHONE_DUPLICATE)
        }
        if (CurrencyFormatter.parseAmount(purchaseAmountRaw) == null) {
            errors.add(ValidationError.INVALID_AMOUNT)
        }
        return errors
    }
}
