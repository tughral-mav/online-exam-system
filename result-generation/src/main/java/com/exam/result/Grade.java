package com.exam.result;

/**
 * Letter grade awarded for an exam, each with the lowest percentage that earns it.
 * Keeping the thresholds here (instead of an if/else ladder elsewhere) means a grading
 * policy change touches only this enum.
 */
public enum Grade {
    A(85),
    B(70),
    C(60),
    D(50),
    F(0);

    private final double minimumPercentage;

    Grade(double minimumPercentage) {
        this.minimumPercentage = minimumPercentage;
    }

    /**
     * The highest grade whose threshold the percentage reaches. Constants are declared from
     * highest to lowest, so the first match is the right one.
     */
    public static Grade forPercentage(double percentage) {
        for (Grade grade : values()) {
            if (percentage >= grade.minimumPercentage) {
                return grade;
            }
        }
        return F;
    }

    public double minimumPercentage() {
        return minimumPercentage;
    }
}
