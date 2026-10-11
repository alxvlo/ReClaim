<%-- Included by every view. The including page declares the page directive, the c taglib and ${title}. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> &middot; ReClaim</title>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/reclaim.css">
</head>
<body>
<nav class="navbar navbar-expand navbar-dark navbar-reclaim mb-4">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/app/board">ReClaim</a>
        <c:choose>
            <c:when test="${not empty sessionScope.currentUser}">
                <ul class="navbar-nav me-auto">
                    <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/app/board">Board</a></li>
                    <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/app/reports/new">Report an item</a></li>
                </ul>
                <span class="navbar-text me-3">Signed in as <strong><c:out value="${sessionScope.currentUser.name}"/></strong>
                    <span class="badge role-badge bg-secondary"><c:out value="${sessionScope.currentUser.roleLabel}"/></span></span>
                <form method="post" action="${pageContext.request.contextPath}/logout" class="d-inline">
                    <button type="submit" class="btn btn-outline-light btn-sm">Log out</button>
                </form>
            </c:when>
            <c:otherwise>
                <div class="ms-auto">
                    <a class="btn btn-outline-light btn-sm" href="${pageContext.request.contextPath}/login">Log in</a>
                    <a class="btn btn-light btn-sm" href="${pageContext.request.contextPath}/register">Register</a>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
<main class="container">
<c:if test="${not empty sessionScope.flash}">
    <%-- Already "show" so the message is readable even if the Bootstrap script fails to load; footer.jsp starts the auto-hide timer (no animation, so it does not blink in). --%>
    <div class="toast-container position-fixed top-0 end-0 mt-5 p-3">
        <div class="toast show text-bg-success border-0" role="status" aria-live="polite" aria-atomic="true" data-bs-delay="4000">
            <div class="d-flex">
                <div class="toast-body"><c:out value="${sessionScope.flash}"/></div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
            </div>
        </div>
    </div>
    <c:remove var="flash" scope="session"/>
</c:if>
<c:if test="${not empty error}">
    <div class="alert alert-danger"><c:out value="${error}"/></div>
</c:if>
<c:if test="${not empty errors}">
    <div class="alert alert-danger">
        <ul class="mb-0">
            <c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach>
        </ul>
    </div>
</c:if>
