package core;

import interfaces.*;
import services.*;
import model.*;
import java.util.*;

public class Main {
    public static void main(String[] args) {
        JsonStorage storage = new JsonStorage();
        ATMService atmService = new ATMServiceImpl(storage);
        TechnicianService technicianService = new TechnicianService(storage);
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.println("\n*******************************");
            System.out.println("* Welcome to ATM Version 1.0  *");
            System.out.println("*******************************");
            System.out.println("1. Customer Login");
            System.out.println("2. Technician Login");
            System.out.println("0. Exit");
            System.out.print("Choice: ");

            String choice = sc.next();
            switch (choice) {
                case "1" -> customerLogin(sc, atmService, storage, storage);
                case "2" -> technicianService.start();
                case "0" -> System.exit(0);
                default -> System.out.println("Invalid option. Please choose 1, 2, or 0.");
            }
        }
    }

    private static void customerLogin(Scanner sc, ATMService atmService, UserRepository userRepo, ATMRepository atmRepo) {
        System.out.print("Account: ");
        String acc = sc.next();
        System.out.print("PIN: ");
        User user = userRepo.authenticate(acc, sc.next());
        if (user == null) {
            System.out.println("Login failed.");
            return;
        }
        customerMenu(sc, atmService, userRepo, atmRepo, user);
    }

    private static void customerMenu(Scanner sc, ATMService atmService, UserRepository userRepo, ATMRepository atmRepo, User user) {
        boolean active = true;
        while (active) {
            System.out.println("\n--- Welcome, " + user.getAccount() + " ---");
            System.out.println("1. Balance\n2. Withdraw\n3. Deposit\n4. Transfer\n5. History\n6. Logout");
            System.out.print("Choice: ");

            String choice = sc.next();
            switch (choice) {
                case "1" -> System.out.println("Balance: " + user.getBalance() + " Euro");
                case "2" -> withdrawAction(sc, atmService, atmRepo, userRepo, user);
                case "3" -> depositAction(sc, atmService, userRepo, user);
                case "4" -> transferAction(sc, userRepo, atmService, user);
                case "5" -> showHistory(user);
                case "6" -> { active = false; continue; }
                default -> { System.out.println("Invalid option."); continue; }
            }
            System.out.print("\nAnother action? (yes/no): ");
            if (!validateYesNo(sc)) active = false;
        }
    }

    private static void withdrawAction(Scanner sc, ATMService atmService, ATMRepository atmRepo, UserRepository userRepo, User user) {
        System.out.print("Amount (Euro): ");
        double amount = readDouble(sc);

        if (amount % 5 != 0 || amount <= 0) {
            System.out.println("Invalid amount. Must be a multiple of 5 (e.g., 5, 10, 15...).");
            return;
        }
        if (amount > user.getBalance()) {
            System.out.println("Insufficient funds.");
            return;
        }

        List<String> options = generateNoteOptions((int) amount);
        System.out.println("\n--- Available Note Combinations ---");
        for (int i = 0; i < options.size(); i++) {
            System.out.println((i + 1) + ". " + options.get(i));
        }
        int exitChoice = options.size() + 1;
        System.out.println(exitChoice + ". Exit Transaction");

        while (true) {
            System.out.print("Select an option: ");
            try {
                String input = sc.next();
                int selection = Integer.parseInt(input);

                if (selection == exitChoice) {
                    System.out.println("Transaction cancelled.");
                    return;
                }

                if (selection > 0 && selection <= options.size()) {
                    if (atmService.withdraw(user, atmRepo.loadATM(), (int) amount)) {
                        userRepo.updateUser(user);
                        System.out.println("Success! Please take your notes: " + options.get(selection - 1));
                        offerReceipt(sc, atmService);
                        return;
                    }
                }
                System.out.print("Invalid option. Choose correct option: ");
            } catch (Exception e) {
                System.out.print("Wrong input. Input correct option (1-" + exitChoice + "): ");
            }
        }
    }

    private static List<String> generateNoteOptions(int amount) {
        List<String> options = new ArrayList<>();

        // Option 1: Standard (Big notes first)
        options.add(calculateNotes(amount, new int[]{100, 50, 20, 10, 5}));

        // Option 2: Mixed (Break at least one big note if possible)
        if (amount >= 50) {
            options.add("1x€20, 2x€10, 2x€5 and " + calculateNotes(amount - 50, new int[]{100, 50, 20, 10, 5}));
        } else if (amount >= 20) {
            options.add(calculateNotes(amount, new int[]{10, 5}));
        }

        // Option 3: Small notes focus
        if (amount <= 200) {
            options.add(calculateNotes(amount, new int[]{20, 10, 5}));
        } else {
            options.add("Small note mix: " + calculateNotes(amount, new int[]{50, 20, 10, 5}));
        }

        return options;
    }

    private static String calculateNotes(int amount, int[] denoms) {
        StringBuilder sb = new StringBuilder();
        int remaining = amount;
        for (int d : denoms) {
            int count = remaining / d;
            if (count > 0) {
                sb.append(count).append("x€").append(d).append(" ");
                remaining %= d;
            }
        }
        return sb.toString().trim().replace(" ", ", ");
    }

    // --- Core Helper Methods for Validation ---

    private static boolean validateYesNo(Scanner sc) {
        while (true) {
            String input = sc.next().toLowerCase();
            if (input.equals("yes")) return true;
            if (input.equals("no")) return false;
            System.out.print("Wrong input. Input correct option (yes/no): ");
        }
    }

    private static double readDouble(Scanner sc) {
        while (true) {
            try {
                return sc.nextDouble();
            } catch (InputMismatchException e) {
                System.out.print("Invalid input. Please input figures or numbers: ");
                sc.next();
            }
        }
    }

    private static void depositAction(Scanner sc, ATMService atmService, UserRepository userRepo, User user) {
        System.out.print("Amount (Euro): ");
        double amount = readDouble(sc);
        user.deposit(amount);
        userRepo.updateUser(user);
        System.out.println("Deposit successful!");
    }

    private static void transferAction(Scanner sc, UserRepository userRepo, ATMService atmService, User user) {
        System.out.print("Recipient Account: ");
        String recipient = sc.next();
        System.out.print("Amount: ");
        double amount = readDouble(sc);
        try {
            userRepo.transfer(user, recipient, amount);
            System.out.println("Transfer done successfully");
        } catch (Exception e) {
            System.out.println("Transfer failed: Account not found.");
        }
    }

    private static void showHistory(User user) {
        System.out.println("\n--- Transaction History ---");
        for (String r : user.getHistory()) System.out.println("- " + r);
    }

    private static void offerReceipt(Scanner sc, ATMService atmService) {
        System.out.print("Would you like a receipt? (yes/no): ");
        if (validateYesNo(sc)) System.out.println("Receipt printed.");
    }
}