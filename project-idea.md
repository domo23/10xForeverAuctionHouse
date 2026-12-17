## 10xForeverAuctionHouse - MVP

### Main problem
I want to browse WOW Forever market outside of the game. There are two sites which are already allowing it, but they are lacking good item filtering, and they do not provide option to notify about watched items.

### Smallest set of functionality
- dashboard for browsing auction house items
- service for fetching auction house data from game
- creating list of watched items
- service for serving notifications for watched items
- service for basic item analysis - I want to know what is the demand for given item, is it stocked enough given historical data

### What is NOT in the scope of MVP
- I don't want to make advanced analysis at the beginning
- I don't want to create any subscription and paid services
- I don't want to integrate recipes and profit calculation
- I don't want to integrate this with ingame addon

### Success criteria
- User can browse market data refreshed by Blizzard approximately each hour
- User can filter equipment items by statistics and enchants
- User can log in to application and create watchlist for desired items
- User will receive live notification when watchlisted item:
    - occurs in the market
    - price drop below given treshold
    - price rise above given treshold
    - stock of items drop below given quantity
- User can check basic item statistics - stock, demand, average price, median price, sell per hour