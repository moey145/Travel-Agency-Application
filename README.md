# Travel Agency

A desktop app for a small travel agency: manage destinations and flights, plan multi-stop trips, and keep track of bookings. Built with Java 21 and JavaFX.

![The trip planner, showing four stops with the flight and price for each leg](docs/planner.png)

## What it does

- **Plan a trip.** Add stops in any order and see the flights and total as you go. The app picks the cheapest flight for each leg, knows when two stops are in the same country, and points out any leg that has no flight.
- **Book it.** A booking keeps its own copy of the flights and prices, so later changes to the agency's data don't affect it.
- **Manage flights and destinations.** Search, sort, add, edit and remove them on one screen.
- **Sign in.** Each person has their own account and bookings. Passwords are salted and hashed.

The flights and prices are made up. A new installation starts with eight destinations and flights between all of their countries, and adding a destination in a new country creates sample flights for it.

![The dashboard](docs/dashboard.png)

## Run it

You need [JDK 21](https://adoptium.net/temurin/releases/?version=21) or later. Everything else is downloaded for you.

```bash
./mvnw javafx:run
```

In Windows PowerShell or Command Prompt, use `.\mvnw` instead of `./mvnw`.

The first time it runs, the app asks you to create an account.

### Build a single file

```bash
./mvnw package
java -jar target/travel-agency.jar
```

The jar only runs on the kind of computer it was built on, because it includes that system's version of JavaFX.

## Your data

Everything is stored in one SQLite file, `.travel-agency/travel-agency.db`, in your home folder. Delete that file to start again. To keep it somewhere else:

```bash
java -Dtravelagency.data=path/to/folder -jar target/travel-agency.jar
```

The file itself isn't encrypted, and there is no way to recover a forgotten password.

## Development

```bash
./mvnw test
```

The tests cover the trip rules, input checks, database and accounts, and also load and use the real screens. GitHub Actions runs them on every pull request and every push to `main`.

```
src/main/java/travelagency/
├── model/      Destinations, flights, trips and bookings, with no database or screen code
├── data/       The SQLite database
├── service/    Rules for changing data, accounts and sample data
└── ui/         One controller for each screen
src/main/resources/travelagency/
├── views/      The screens, in FXML
├── images/
└── style.css
```

## Credits

Interface icons are [Material Icons](https://github.com/google/material-design-icons) by Google, under the Apache License 2.0.
