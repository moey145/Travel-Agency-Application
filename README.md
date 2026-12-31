# Travel Agency

A desktop app for a small travel agency: plan multi-stop trips for your customers, book them, and print a day-by-day itinerary. Built with Java 21 and JavaFX.

![The trip planner, showing each stop with its dates, nights, flight and price](docs/planner.png)

## What it does

- **Plan a trip.** Choose a start date, add stops and set the nights at each one. The app works out every date, picks the cheapest flight that works for each leg, and points out legs with no flight that day or too little time to connect. You can choose a different flight, or ask for the cheapest order to visit the stops.
- **Book it for a customer.** Keep contact details, notes and past trips for each customer. A booking keeps its own copy of the flights and prices, so later changes to the agency's data don't affect it.
- **Change, copy or print it.** Edit a booked trip, use it as the start of a new one, or save the itinerary as a PDF.
- **See how things are going.** The dashboard charts bookings and flight sales for the last six months.
- **Work as a team.** Staff look after customers and trips. Admins can also change flights, destinations and people, reset passwords, and back up or restore everything.
- **Work in the dark.** Light and dark themes.

The flights and prices are made up. A new installation starts with eight destinations and flights between all of their countries, and adding a destination in a new country creates sample flights for it.

![The dashboard](docs/dashboard.png)

## Install it on Windows

Download the `.msi` file from the [latest release](https://github.com/moey145/Travel-Agency-Application/releases/latest) and open it. You don't need Java.

The installer isn't signed, so Windows may say it "protected your PC". If you're happy to continue, choose **More info**, then **Run anyway**.

The first time it runs, the app asks you to create an account. That person is the first admin.

## Run it from the source

You need [JDK 21](https://adoptium.net/temurin/releases/?version=21) or later. Everything else is downloaded for you.

```bash
./mvnw javafx:run
```

In Windows PowerShell or Command Prompt, use `.\mvnw` instead of `./mvnw`.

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

The file isn't encrypted, and neither are backups, so keep both somewhere safe. An admin can reset anyone else's password, but nobody can recover the password of the only admin. It's worth having two.

### Upgrading from 2.0

Your data is upgraded the first time you open the new version, after a copy is saved next to it as `travel-agency.db.version-1.backup`.

- Everyone who already has an account becomes an admin, and everyone can now see all the trips.
- Existing flights are given made-up times and run every day. Edit them if you need real ones.
- Trips you had already booked have no customer or dates. You can add them with **Change**.

## Development

```bash
./mvnw test
```

The tests cover the trip rules, input checks, database, upgrades, backups, accounts and PDFs, and also load and use the real screens. GitHub Actions runs them on every pull request and every push to `main`.

```
src/main/java/travelagency/
├── model/      Flights, customers, trips and bookings, with no database or screen code
├── data/       The SQLite database
├── service/    Rules for changing data, accounts, PDFs and sample data
└── ui/         One controller for each screen
src/main/resources/travelagency/
├── views/      The screens, in FXML
├── fonts/      Used in PDFs
├── images/
├── style.css
└── dark.css    The colours for the dark theme
packaging/      Builds the Windows installer
```

### Release a new version

Change the version in `pom.xml`, commit it, then push a matching tag such as `v2.1.0`. GitHub Actions tests it, builds the installer and publishes the release.

To build the installer yourself, install [WiX 3](https://github.com/wixtoolset/wix3/releases) and run `.\packaging\build-installer.ps1` after `.\mvnw package`.

## Credits

Interface icons are [Material Icons](https://github.com/google/material-design-icons) by Google, under the Apache License 2.0. PDFs use the [Liberation fonts](https://github.com/liberationfonts/liberation-fonts), under the SIL Open Font License 1.1.
